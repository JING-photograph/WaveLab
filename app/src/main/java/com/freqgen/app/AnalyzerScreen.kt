package com.freqgen.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.freqgen.audio.Session
import com.freqgen.audio.Stage
import com.freqgen.dsp.InputFrame
import com.freqgen.ui.AppLayout
import com.freqgen.ui.SpectrumTrace
import com.freqgen.ui.SpectrumFrequencyAxis
import com.freqgen.ui.WaveformTrace
import com.freqgen.ui.WavePrimaryAction
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.freqgen.ui.WaveCard
import com.freqgen.ui.HistoryGlyph
import com.freqgen.ui.RecordGlyph
import com.freqgen.ui.WaveIconButton
import com.freqgen.ui.WavePage
import com.freqgen.ui.StopOutputGlyph
import com.freqgen.ui.wavePlotSurface
import kotlin.math.roundToInt

@Composable
internal fun RemoteOutputAction(session: Session, stop: () -> Unit) {
    val label = when (session.stage) {
        Stage.STARTING -> "取消输出启动"
        Stage.PLAYING -> "停止输出"
        Stage.STOPPING -> if (session.pending) "取消重启" else "正在停止输出"
        Stage.IDLE, Stage.FAILED -> return
    }
    WaveIconButton(
        label = label,
        onClick = stop,
        enabled = !session.locked && (session.stage != Stage.STOPPING || session.pending),
    ) { StopOutputGlyph() }
}

@Composable
internal fun AnalyzerScreen(
    layout: AppLayout,
    onOpenRecordings: () -> Unit,
    waveformWindowMs: Int,
    spectrumLogarithmic: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()
    val capture = remember(scope) { CaptureController(context.applicationContext as FreqGenApplication, scope) }
    val stage = capture.stage
    val recording = stage == CaptureStage.Recording
    val ready = recording || stage == CaptureStage.Monitoring
    val running = ready || stage == CaptureStage.Starting
    val latest = capture.latest
    val error = capture.error
    var requesting by remember { mutableStateOf(false) }
    var requestedHere by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val permission = Manifest.permission.RECORD_AUDIO
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (requesting) {
            denied = !granted
            if (granted && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                capture.start(waveformWindowMs)
            }
        }
        requesting = false
    }
    val openSettings = denied && requestedHere && !activity.shouldShowRequestPermissionRationale(permission)
    fun startCapture() {
        denied = false
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            capture.start(waveformWindowMs)
        } else {
            requesting = true
            requestedHere = true
            launcher.launch(permission)
        }
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                capture.stop()
                requesting = false
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val canStart = stage == CaptureStage.Idle && !requesting
    WavePage("音频分析仪", layout, actions = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
            if (running) {
                WaveIconButton(
                    label = if (recording) "停止录制" else "开始录制",
                    enabled = ready,
                    onClick = capture::toggleRecording,
                ) { RecordGlyph(recording, Modifier.size(24.dp)) }
            } else {
                WaveIconButton("录音列表", onOpenRecordings, enabled = canStart) {
                    HistoryGlyph(Modifier.size(24.dp))
                }
            }
        }
    }) { headerHeight ->
        val visible = latest
        val frame = visible?.frame
        val status = when {
            error != null -> error.orEmpty()
            denied -> "需要麦克风权限才能采集"
            stage == CaptureStage.Stopping -> "正在结束采集"
            running && recording && frame != null -> "录制中 · 单声道 · ${frame.sampleRate} Hz"
            !running && frame == null -> "音频仅在本机实时分析"
            frame == null -> "正在连接麦克风"
            !running -> "已停止 · 保留最后读数"
            else -> "${visible.inputName} · 单声道 · ${frame.sampleRate} Hz"
        }
        AnalyzerPanels(
            layout = layout,
            headerHeight = headerHeight,
            frame = frame,
            status = status,
            waveformTitle = "输入波形 · ${waveformWindowLabel(waveformWindowMs)}",
            spectrumLogarithmic = spectrumLogarithmic,
        ) {
            WavePrimaryAction(
                label = when {
                    requesting -> "等待授权"
                    stage == CaptureStage.Stopping -> "正在结束采集"
                    running && latest == null -> "取消启动"
                    running -> "停止采集"
                    openSettings -> "打开应用设置"
                    else -> "▶  开始采集"
                },
                layout = layout,
                active = running,
                onClick = {
                    when {
                        running -> capture.stop()
                        openSettings && ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED ->
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                        else -> startCapture()
                    }
                },
                enabled = running || canStart,
            )
        }
    }
}

@Composable
internal fun BoxWithConstraintsScope.AnalyzerPanels(
    layout: AppLayout,
    headerHeight: Dp,
    frame: InputFrame?,
    status: String,
    waveformTitle: String,
    spectrumLogarithmic: Boolean = true,
    waveformControls: (@Composable ColumnScope.() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val horizontalPadding = layout.pageHorizontalPadding(maxWidth)
    val compact = maxHeight - headerHeight < 550.dp
    val cardSpacing = layout.sectionSpacing
    val cardPadding = if (compact) 6.dp else 12.dp
    val textStyle = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium

    val inputCard: @Composable () -> Unit = {
        WaveCard(verticalPadding = cardPadding, spacing = if (compact) 2.dp else 6.dp) {
            Text(status, style = textStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "RMS ${level(frame?.rms)}",
                style = textStyle, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val clipped = frame?.clipped == true
            Text(
                "峰值 ${level(frame?.peak)}",
                modifier = if (clipped) Modifier.semantics { stateDescription = "疑似削波" } else Modifier,
                color = if (clipped) MaterialTheme.colorScheme.error else Color.Unspecified,
                style = textStyle, fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val waveformCard: @Composable () -> Unit = {
        WaveCard(verticalPadding = cardPadding, spacing = 4.dp) {
            Text(waveformTitle, fontWeight = FontWeight.SemiBold)
            Column(Modifier.weight(1f).fillMaxWidth().wavePlotSurface().padding(8.dp)) {
                WaveformTrace(frame?.waveform, Modifier.weight(1f).fillMaxWidth())
            }
            waveformControls?.invoke(this)
        }
    }
    val spectrumCard: @Composable () -> Unit = {
        WaveCard(verticalPadding = cardPadding, spacing = 4.dp) {
            Text("频谱 · 峰值 ${frame?.peakHz?.roundToInt()?.let { "$it Hz" } ?: "—"}", fontWeight = FontWeight.SemiBold)
            Column(Modifier.weight(1f).fillMaxWidth().wavePlotSurface().padding(8.dp)) {
                SpectrumTrace(
                    frame?.spectrum,
                    frame?.config?.binHz ?: 0f,
                    spectrumLogarithmic,
                    Modifier.weight(1f),
                )
                SpectrumFrequencyAxis(spectrumLogarithmic)
            }
        }
    }

    val contentWidth = layout.pageMaxWidth
    Column(
        Modifier.align(Alignment.TopCenter).widthIn(max = contentWidth)
            .fillMaxSize().padding(top = headerHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val charts = Modifier.weight(1f).fillMaxWidth().padding(horizontal = horizontalPadding)
        val spectrumWeight = if (waveformControls == null) 1.15f else 1f
        val waveformWeight = if (waveformControls == null) 0.85f else 1.4f
        Column(charts, verticalArrangement = Arrangement.spacedBy(cardSpacing)) {
            if (layout.twoPane) {
                Row(Modifier.weight(spectrumWeight), horizontalArrangement = Arrangement.spacedBy(layout.columnGap)) {
                    Box(Modifier.weight(1f)) { inputCard() }
                    Box(Modifier.weight(1f).fillMaxHeight()) { spectrumCard() }
                }
            } else {
                inputCard()
                Box(Modifier.weight(spectrumWeight)) { spectrumCard() }
            }
            Box(Modifier.weight(waveformWeight)) { waveformCard() }
        }
        Spacer(Modifier.height(cardSpacing))
        footer()
    }
}

private fun level(value: Float?) =
    if (value != null && value.isFinite()) "%.1f dBFS".format(value) else "— dBFS"
