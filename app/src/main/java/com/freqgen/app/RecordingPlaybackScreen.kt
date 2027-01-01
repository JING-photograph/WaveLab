package com.freqgen.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.freqgen.audio.WavAnalysisReader
import com.freqgen.dsp.InputFrame
import com.freqgen.ui.AppLayout
import com.freqgen.ui.BackArrowGlyph
import com.freqgen.ui.WaveIconButton
import com.freqgen.ui.WavePage
import com.freqgen.ui.WavePrimaryAction
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext


@Composable
internal fun RecordingPlaybackScreen(layout: AppLayout, file: File, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    var duration by remember(file) { mutableIntStateOf(0) }
    var position by remember(file) { mutableIntStateOf(0) }
    var seekPosition by remember(file) { mutableStateOf<Float?>(null) }
    var playing by remember(file) { mutableStateOf(false) }
    var error by remember(file) { mutableStateOf<String?>(null) }
    var frame by remember(file) { mutableStateOf<InputFrame?>(null) }
    var analysisError by remember(file) { mutableStateOf<String?>(null) }
    var seeking by remember(file) { mutableStateOf(false) }
    val manager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val attributes = remember {
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    }
    val focus = remember(file, manager) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change < 0 && playing) {
                    player?.let {
                        it.pause()
                        if (!seeking) position = it.currentPosition
                    }
                    playing = false
                }
            }
            .build()
    }

    DisposableEffect(file, lifecycle) {
        val preview = MediaPlayer()
        fun pausePreview() {
            if (playing) {
                preview.pause()
                if (!seeking) position = preview.currentPosition
                playing = false
                manager.abandonAudioFocusRequest(focus)
            }
        }
        val noisy = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pausePreview()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) pausePreview()
        }
        context.registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        lifecycle.addObserver(observer)
        try {
            preview.setAudioAttributes(attributes)
            file.inputStream().use { preview.setDataSource(it.fd) }
            preview.setOnPreparedListener {
                duration = it.duration.coerceAtLeast(0)
                player = it
            }
            preview.setOnCompletionListener {
                position = duration
                seeking = false
                playing = false
                manager.abandonAudioFocusRequest(focus)
            }
            preview.setOnSeekCompleteListener {
                position = it.currentPosition
                seeking = false
            }
            preview.setOnErrorListener { _, _, _ ->
                player = null
                playing = false
                error = "无法播放此录音"
                manager.abandonAudioFocusRequest(focus)
                true
            }
            preview.prepareAsync()
        } catch (_: IOException) {
            error = "无法打开此录音"
        } catch (_: RuntimeException) {
            error = "无法打开此录音"
        }
        onDispose {
            context.unregisterReceiver(noisy)
            lifecycle.removeObserver(observer)
            playing = false
            player = null
            manager.abandonAudioFocusRequest(focus)
            preview.release()
        }
    }
    LaunchedEffect(playing, player) {
        while (playing) {
            if (!seeking) position = player?.currentPosition ?: position
            delay(50)
        }
    }

    LaunchedEffect(file) {
        try {
            withContext(Dispatchers.IO) {
                WavAnalysisReader(file).use { wav ->
                    snapshotFlow { seekPosition?.toInt() ?: position }.conflate().collect { time ->
                        val next = wav.frameAt(time)
                        withContext(Dispatchers.Main.immediate) { frame = next }
                    }
                }
            }
        } catch (_: IOException) {
            analysisError = "无法分析此录音"
        }
    }

    WavePage(
        title = title,
        layout = layout,
        navigation = { WaveIconButton("返回录音列表", onBack) { BackArrowGlyph() } },
    ) { headerHeight ->
        val status = error ?: analysisError ?: frame?.let {
            "录音回放 · 单声道 · ${it.sampleRate} Hz"
        } ?: "正在读取录音"
        val sliderWidth = layout.controlMaxWidth
        AnalyzerPanels(layout, headerHeight, frame, status, waveformTitle = "录音波形 · 40 ms") {
            Column(Modifier.widthIn(max = sliderWidth).fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    "${previewTime(seekPosition?.toInt() ?: position)} / ${previewTime(duration)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(
                    value = (seekPosition ?: position.toFloat()).coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    enabled = player != null && duration > 0,
                    onValueChange = { seekPosition = it },
                    onValueChangeFinished = {
                        val target = seekPosition?.toInt()
                        if (target != null) {
                            player?.let {
                                position = target
                                seeking = true
                                it.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
                            }
                        }
                        seekPosition = null
                    },
                )
            }
            WavePrimaryAction(
                label = if (playing) "暂停" else "播放",
                layout = layout,
                enabled = player != null,
                onClick = {
                    player?.let {
                        if (playing) {
                            it.pause()
                            if (!seeking) position = it.currentPosition
                            playing = false
                            manager.abandonAudioFocusRequest(focus)
                        } else if (manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                            error = null
                            if (position >= duration) position = 0
                            it.start()
                            playing = true
                        } else {
                            error = "当前无法播放，请稍后重试"
                        }
                    }
                },
            )
        }
    }
}

private fun previewTime(milliseconds: Int): String {
    val seconds = milliseconds / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
