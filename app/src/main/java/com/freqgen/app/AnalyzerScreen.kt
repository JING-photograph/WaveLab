package com.freqgen.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.freqgen.audio.MicrophoneCapture
import com.freqgen.audio.MicrophoneFrame
import com.freqgen.audio.Session
import com.freqgen.audio.Stage
import com.freqgen.dsp.InputFrame
import com.freqgen.ui.AppLayout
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
import com.freqgen.ui.WaveTextButton
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
internal fun RemoteOutputAction(session: Session, stop: () -> Unit) {
    val label = when (session.stage) {
        Stage.STARTING -> "取消输出启动"
        Stage.PLAYING -> "停止输出"
        Stage.STOPPING -> if (session.pending) "取消重启" else "正在停止输出"
        Stage.IDLE, Stage.FAILED -> return
    }
    WaveTextButton(onClick = stop, enabled = !session.locked && (session.stage != Stage.STOPPING || session.pending)) {
        Text(label)
    }
}

@Composable
internal fun AnalyzerScreen(
    layout: AppLayout,
    onOpenRecordings: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var running by remember { mutableStateOf(false) }
    var requesting by remember { mutableStateOf(false) }
    var requestedHere by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var latest by remember { mutableStateOf<MicrophoneFrame?>(null) }
    val recordingTarget = remember { AtomicReference<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var captureActive by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val permission = Manifest.permission.RECORD_AUDIO
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (requesting) {
            denied = !granted
            running = granted && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        requesting = false
    }
    val openSettings = denied && requestedHere && !activity.shouldShowRequestPermissionRationale(permission)
    fun startCapture() {
        error = null
        latest = null
        denied = false
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            running = true
        } else {
            requesting = true
            requestedHere = true
            launcher.launch(permission)
        }
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                running = false
                requesting = false
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        captureActive = true
        ready = false
        try {
            MicrophoneCapture.collect(context.getSystemService(AudioManager::class.java), recordingTarget::get) { frame ->
                withContext(Dispatchers.Main.immediate) {
                    latest = frame
                    ready = true
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: IOException) {
            error = failure.message ?: "无法保存录音"
            running = false
        } catch (failure: IllegalStateException) {
            error = failure.message ?: "无法读取麦克风"
            latest = null
            running = false
        } catch (_: RuntimeException) {
            error = "无法读取麦克风，请重试"
            latest = null
            running = false
        } finally {
            recordingTarget.set(null)
            recording = false
            ready = false
            captureActive = false
        }
    }

    val canStart = !running && !requesting && !captureActive
    WavePage("音频分析仪", layout, actions = {
        actions()
        if (running) {
            WaveIconButton(
                label = if (recording) "停止录制" else "开始录制",
                enabled = ready,
                onClick = {
                    if (recording) {
                        recordingTarget.set(null)
                        recording = false
                    } else {
                        recordingTarget.set(newRecordingFile(context.noBackupFilesDir))
                        recording = true
                    }
                },
            ) { RecordGlyph(recording, Modifier.size(24.dp)) }
        } else {
            WaveIconButton("录音列表", onOpenRecordings, enabled = canStart) {
                HistoryGlyph(Modifier.size(24.dp))
            }
        }
    }) { headerHeight ->
        val visible = latest
        val frame = visible?.frame
        val status = when {
            error != null -> error.orEmpty()
            denied -> "需要麦克风权限才能采集"
            !running && captureActive -> "正在结束采集"
            running && recording && frame != null -> "录制中 · 单声道 · ${frame.sampleRate} Hz"
            !running && frame == null -> "音频仅在本机实时分析"
            frame == null -> "正在连接麦克风"
            !running -> "已停止 · 保留最后读数"
            else -> "${visible.inputName} · 单声道 · ${frame.sampleRate} Hz"
        }
        AnalyzerPanels(layout, headerHeight, frame, status) {
            WavePrimaryAction(
                label = when {
                    requesting -> "等待授权"
                    !running && captureActive -> "正在结束采集"
                    running && latest == null -> "取消启动"
                    running -> "停止采集"
                    openSettings -> "打开应用设置"
                    else -> "▶  开始采集"
                },
                layout = layout,
                active = running,
                onClick = {
                    when {
                        running -> running = false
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
    waveformTitle: String = "输入波形 · 40 ms",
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
            Trace(frame?.waveform, false, frame?.sampleRate ?: 48000, Modifier.weight(1f))
        }
    }
    val spectrumCard: @Composable () -> Unit = {
        WaveCard(verticalPadding = cardPadding, spacing = 4.dp) {
            Text("频谱 · 峰值 ${frame?.peakHz?.roundToInt()?.let { "$it Hz" } ?: "—"}", fontWeight = FontWeight.SemiBold)
            Trace(frame?.spectrum, true, frame?.sampleRate ?: 48000, Modifier.weight(1f))
            SpectrumFrequencyAxis()
        }
    }

    val contentWidth = layout.pageMaxWidth
    Column(
        Modifier.align(Alignment.TopCenter).widthIn(max = contentWidth)
            .fillMaxSize().padding(top = headerHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val charts = Modifier.weight(1f).fillMaxWidth().padding(horizontal = horizontalPadding)
        if (layout.twoPane) {
            Row(charts, horizontalArrangement = Arrangement.spacedBy(layout.columnGap)) {
                Column(Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(cardSpacing)) {
                    inputCard()
                    Box(Modifier.weight(1f)) { waveformCard() }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) { spectrumCard() }
            }
        } else {
            Column(charts, verticalArrangement = Arrangement.spacedBy(cardSpacing)) {
                inputCard()
                Box(Modifier.weight(0.85f)) { waveformCard() }
                Box(Modifier.weight(1.15f)) { spectrumCard() }
            }
        }
        Spacer(Modifier.height(cardSpacing))
        footer()
    }
}

private const val spectrumMinHz = 20f
private const val spectrumMaxHz = 20_000f
private val spectrumTicks = listOf(20f to "20 Hz", 1000f to "1 kHz", 20_000f to "20 kHz")

private fun spectrumPosition(hz: Float): Float =
    ln(hz / spectrumMinHz) / ln(spectrumMaxHz / spectrumMinHz)

@Composable
private fun SpectrumFrequencyAxis() {
    Layout(
        content = {
            spectrumTicks.forEach { (_, label) ->
                Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val height = labels.maxOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            labels.forEachIndexed { index, label ->
                val tick = (spectrumPosition(spectrumTicks[index].first) * width).roundToInt()
                val left = (tick - label.width / 2).coerceIn(0, width - label.width)
                label.place(left, 0)
            }
        }
    }
}

private fun level(value: Float?) =
    if (value != null && value.isFinite()) "%.1f dBFS".format(value) else "— dBFS"

@Composable
private fun Trace(values: FloatArray?, spectrum: Boolean, rate: Int, modifier: Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth()) {
        val baseline = if (spectrum) size.height else size.height / 2
        drawLine(grid, Offset(0f, baseline), Offset(size.width, baseline))
        if (spectrum) {
            val x = spectrumPosition(1000f) * size.width
            drawLine(grid, Offset(x, 0f), Offset(x, baseline))
        }
        if (values == null) return@Canvas
        var previous: Offset? = null
        for (index in values.indices) {
            val frequency = index.toFloat() * rate / 4096
            if (spectrum && frequency !in spectrumMinHz..spectrumMaxHz) continue
            val x = if (spectrum) spectrumPosition(frequency) else index / values.lastIndex.toFloat()
            val y = if (spectrum) -values[index].coerceIn(-100f, 0f) / 100f else (1 - values[index]) / 2
            val point = Offset(x * size.width, y * size.height)
            previous?.let { drawLine(tint, it, point, strokeWidth = 1.5.dp.toPx()) }
            previous = point
        }
    }
}
