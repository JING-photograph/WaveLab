package com.freqgen.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.freqgen.audio.Stage
import com.freqgen.dsp.*
import com.freqgen.ui.AppLayout
import com.freqgen.ui.GeneratorHome
import com.freqgen.ui.Choice
import com.freqgen.ui.FrequencySection
import com.freqgen.ui.ParameterSlider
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
                Row {
                    TextButton({ right = false }, enabled = editingRight) { Text("L 左声道") }
                    TextButton({ right = true }, enabled = !editingRight) { Text("R 右声道") }
                }
            }
            WaveformPanel(engine, state.stage == Stage.PLAYING, plan, waveHeight)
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
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
            } else if (wave == Wave.SWEEP) {
                val sweep = channel.sweep
                OutlinedButton({ sweepOpen = true }) { Text("${sweep.start} → ${sweep.end} Hz · ${sweep.ms} ms") }
            }
            ParameterSlider("输出电平", channel.db, -90f..0f, formatDb(channel.db)) {
                update(channel.copy(db = round(it * 10) / 10))
            }
        },
        advanced = { SignalControls(plan, channel, ::update, engine::configure, state.stage) },
    )
    if (frequencyOpen) FreqInputDialog(channel.hz, { frequencyOpen = false }) {
        frequency(it.toDouble(), false)
        frequencyOpen = false
    }
    if (sweepOpen) SweepDialog(channel.sweep, { sweepOpen = false }) {
        update(channel.copy(sweep = it))
        sweepOpen = false
    }
}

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
        ParameterSlider("占空比", channel.duty * 100, limit.toFloat()..(100 - limit).toFloat(),
            "${(channel.duty * 100).roundToInt()}%") {
            update(channel.copy(duty = round(it) / 100), false)
        }
    }
    if (channel.wave == Wave.SAW) {
        Choice(if (channel.falling) "下降" else "上升", listOf("上升", "下降")) {
            update(channel.copy(falling = it == 1), false)
        }
    }
    if (!channel.noise) {
        ParameterSlider("初相", channel.phase, 0f..360f, "${channel.phase.toInt()}°") {
            update(channel.copy(phase = round(it)), false)
        }
    }
    if (plan.route == Route.PHASE) {
        ParameterSlider("右路相位差", plan.offset, 0f..360f, "${plan.offset.toInt()}°") {
            configure(plan.copy(offset = round(it)), false)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (stage == Stage.IDLE || stage == Stage.FAILED) {
            Choice("${plan.rate} Hz", listOf("44100 Hz", "48000 Hz")) {
                val rate = if (it == 0) 44100 else 48000
                configure(plan.copy(rate = rate, left = plan.left.safeDuty(rate),
                    right = plan.right.safeDuty(rate)), false)
            }
        }
        TextButton({ update(channel.copy(muted = !channel.muted), false) }) {
            Text(if (channel.muted) "取消静音" else "静音")
        }
        if (plan.route == Route.INDEPENDENT) {
            TextButton({ update(channel.copy(inverted = !channel.inverted), false) }) {
                Text(if (channel.inverted) "恢复极性" else "反相")
            }
        }
    }
}
