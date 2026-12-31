package com.freqgen.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.freqgen.audio.Stage
import com.freqgen.dsp.*
import com.freqgen.ui.WaveDivider
import com.freqgen.ui.WaveSegmentedControl
import com.freqgen.ui.WaveNavigationRow
import com.freqgen.ui.AppLayout
import com.freqgen.ui.FrequencySection
import com.freqgen.ui.GeneratorHome
import com.freqgen.ui.OptionCard
import com.freqgen.ui.ParameterSlider
import com.freqgen.ui.WaveCard
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
internal fun MainScreen(
    layout: AppLayout,
    backgroundPlay: Boolean,
    rememberParams: Boolean,
    onOpenSettings: () -> Unit,
    ensureNotificationPermission: () -> Unit,
) {
    val context = LocalContext.current
    val engine = context.engine
    val state by engine.session.collectAsState()
    val plan by engine.plan.collectAsState()
    val id = state.id
    val active = state.active
    var right by rememberSaveable { mutableStateOf(false) }
    val editingRight = right && plan.route == Route.INDEPENDENT
    val channel = if (editingRight) plan.right else plan.left
    val wave = channel.wave
    var frequencyOpen by remember { mutableStateOf(false) }
    var sweepOpen by remember { mutableStateOf(false) }
    var presetsOpen by rememberSaveable { mutableStateOf(false) }
    val settings = remember { AppSettings(context) }

    DisposableEffect(rememberParams) {
        onDispose { if (rememberParams) settings.savePlan(engine.plan.value) }
    }

    fun update(c: Channel, glide: Boolean = false) {
        val current = engine.plan.value
        val adjusted = c.safeDuty(current.rate)
        val next = if (editingRight) current.copy(right = adjusted)
        else current.copy(left = adjusted, route = if (c.noise && current.route == Route.PHASE)
            Route.LINKED else current.route)
        engine.configure(next, glide)
        if (!glide && c.hz != channel.hz) settings.savePlan(next)
    }

    fun frequency(hz: Double, glide: Boolean) {
        update(channel.copy(hz = round(hz * 10) / 10), glide)
    }

    val status = when (state.stage) {
        Stage.IDLE -> "已停止"
        Stage.STARTING -> "正在启动"
        Stage.PLAYING -> "正在输出"
        Stage.STOPPING -> if (state.pending) "等待重启" else "正在停止"
        Stage.FAILED -> state.error ?: "输出中断"
    }

    val routes = Route.entries.filter { !channel.noise || it != Route.PHASE }
    GeneratorHome(
        layout = layout,
        status = status,
        active = active,
        canToggle = !state.locked,
        routeLabel = routeNames[plan.route.ordinal],
        routes = routes.map { routeNames[it.ordinal] },
        onRoute = { index ->
            engine.configure(plan.switch(routes[index], editingRight))
            right = false
        },
        onSettings = onOpenSettings,
        onToggle = {
            if (active) Playback.stop(context, id)
            else {
                if (backgroundPlay) ensureNotificationPermission()
                Playback.start(context, id)
            }
        },
        waveformLabel = waveNames[wave.ordinal],
        waveforms = waveNames,
        onWaveform = { update(channel.copy(wave = Wave.entries[it])) },
        signal = { waveHeight ->
            if (plan.route == Route.INDEPENDENT) {
                WaveSegmentedControl(
                    options = listOf("L 左声道", "R 右声道"),
                    selectedIndex = if (editingRight) 1 else 0,
                    onSelect = { right = it == 1 },
                )
            }
            WaveformPanel(engine, state.stage == Stage.PLAYING, waveHeight)
        },
        parameters = {
            if (!channel.noise && wave != Wave.SWEEP) {
                val presets = listOf(100.0, 400.0, 1000.0, 10000.0)
                FrequencySection(
                    formatFreq(channel.hz), freqToProgress(channel.hz), presets.map(::presetLabel),
                    onSlide = { frequency(progressToFreq(it), true) },
                    onPreset = { frequency(presets[it], false) },
                    onOpenDialog = { frequencyOpen = true },
                )
                WaveDivider(4.dp)
            } else if (wave == Wave.SWEEP) {
                val sweep = channel.sweep
                WaveNavigationRow(
                    label = "扫频参数",
                    supportingContent = {
                        Text(
                            "${sweep.start} → ${sweep.end} Hz · ${sweep.ms} ms",
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = { sweepOpen = true },
                )
            }
            ParameterSlider("输出电平", channel.db, -90f..0f, formatDb(channel.db)) {
                update(channel.copy(db = round(it * 10) / 10))
            }
        },
        onOpenPresets = { presetsOpen = true },
        advanced = { SignalControls(plan, channel, ::update, engine::configure, state.stage) },
    )
    if (presetsOpen) {
        SignalPresetsSheet(
            layout = layout,
            repository = (context.applicationContext as FreqGenApplication).presets,
            currentPlan = { engine.plan.value },
            canLoad = state.stage.canLoadPreset,
            onDismiss = { presetsOpen = false },
            onLoad = { preset ->
                if (!engine.session.value.stage.canLoadPreset) {
                    false
                } else {
                    engine.configure(preset.plan)
                    val applied = engine.plan.value == preset.plan
                    if (applied) {
                        right = false
                        settings.savePlan(preset.plan)
                        presetsOpen = false
                    }
                    applied
                }
            },
        )
    }
    if (frequencyOpen) FreqInputDialog(channel.hz, { frequencyOpen = false }) {
        frequency(it.toDouble(), false)
        frequencyOpen = false
    }
    if (sweepOpen) SweepDialog(channel.sweep, { sweepOpen = false }) {
        update(channel.copy(sweep = it))
        sweepOpen = false
    }
}

private val Stage.canLoadPreset: Boolean
    get() = this == Stage.IDLE || this == Stage.FAILED

@Composable
private fun SignalControls(
    plan: RenderPlan,
    channel: Channel,
    update: (Channel, Boolean) -> Unit,
    configure: (RenderPlan, Boolean) -> Unit,
    stage: Stage
) {
    if (channel.wave == Wave.SQUARE) {
        val limit = channel.minDuty(plan.rate)
        WaveCard(verticalPadding = 12.dp) {
            ParameterSlider("占空比", channel.duty * 100, limit.toFloat()..(100 - limit).toFloat(),
                "${(channel.duty * 100).roundToInt()}%") {
                update(channel.copy(duty = round(it) / 100), false)
            }
        }
    }
    if (channel.wave == Wave.SAW) {
        OptionCard(
            title = "方向",
            options = listOf("上升", "下降"),
            selectedIndex = if (channel.falling) 1 else 0,
        ) {
            update(channel.copy(falling = it == 1), false)
        }
    }
    if (!channel.noise) {
        WaveCard(verticalPadding = 12.dp) {
            ParameterSlider("初相", channel.phase, 0f..360f, "${channel.phase.toInt()}°") {
                update(channel.copy(phase = round(it)), false)
            }
        }
    }
    if (plan.route == Route.PHASE) {
        WaveCard(verticalPadding = 12.dp) {
            ParameterSlider("右路相位差", plan.offset, 0f..360f, "${plan.offset.toInt()}°") {
                configure(plan.copy(offset = round(it)), false)
            }
        }
    }
    OptionCard(
        title = "采样率",
        options = listOf("44100 Hz", "48000 Hz"),
        selectedIndex = if (plan.rate == 44100) 0 else 1,
        enabled = stage == Stage.IDLE || stage == Stage.FAILED,
    ) {
        val rate = if (it == 0) 44100 else 48000
        configure(plan.copy(rate = rate, left = plan.left.safeDuty(rate),
            right = plan.right.safeDuty(rate)), false)
    }
    if (plan.route == Route.INDEPENDENT) {
        OptionCard(
            title = "极性",
            options = listOf("正常", "反相"),
            selectedIndex = if (channel.inverted) 1 else 0,
        ) {
            update(channel.copy(inverted = it == 1), false)
        }
    }
}
