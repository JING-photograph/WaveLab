package com.freqgen.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.freqgen.dsp.WAVEFORM_WINDOW_MS
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.freqgen.ui.AppLayout
import com.freqgen.ui.BackArrowGlyph
import com.freqgen.ui.WaveIconButton
import com.freqgen.ui.WavePage
import com.freqgen.ui.WavePrimaryAction
import com.freqgen.ui.WaveSlider
import java.io.File
import java.util.Locale


@Composable
internal fun RecordingPlaybackScreen(
    layout: AppLayout,
    file: File,
    title: String,
    onBack: () -> Unit,
    waveformWindowMs: Int = WAVEFORM_WINDOW_MS,
    spectrumLogarithmic: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val controller = remember(file, lifecycle, scope, waveformWindowMs) {
        RecordingPlaybackController(
            context.applicationContext as FreqGenApplication,
            file,
            scope,
            waveformWindowMs,
        )
    }
    DisposableEffect(controller) {
        controller.open()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.pause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            controller.close()
        }
    }
    LaunchedEffect(controller) { controller.analyze() }

    val frame = controller.frame
    val duration = controller.duration
    val seekPosition = controller.seekPosition
    val position = controller.position
    WavePage(
        title = title,
        layout = layout,
        navigation = { WaveIconButton("返回录音列表", onBack) { BackArrowGlyph() } },
    ) { headerHeight ->
        val status = controller.error ?: controller.analysisError ?: frame?.let {
            "录音回放 · 单声道 · ${it.sampleRate} Hz"
        } ?: "正在读取录音"
        AnalyzerPanels(
            layout,
            headerHeight,
            frame,
            meter = { compact ->
                MeterReadout(frame, controller.level, controller.meterOffset, status, compact)
            },
            waveformTitle = "录音波形 · ${waveformWindowLabel(waveformWindowMs)}",
            spectrumLogarithmic = spectrumLogarithmic,
            waveformControls = {
                Text(
                    "${previewTime(seekPosition?.toInt() ?: position)} / ${previewTime(duration)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                WaveSlider(
                    value = (seekPosition ?: position.toFloat()).coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    enabled = controller.ready && duration > 0,
                    onValueChange = { controller.seekPosition = it },
                    onValueChangeFinished = controller::finishSeek,
                )
            },
        ) {
            WavePrimaryAction(
                label = if (controller.playing) "暂停" else "播放",
                layout = layout,
                enabled = controller.ready,
                onClick = controller::toggle,
            )
        }
    }
}

private fun previewTime(milliseconds: Int): String {
    val seconds = milliseconds / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
