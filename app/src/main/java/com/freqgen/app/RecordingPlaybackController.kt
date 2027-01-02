package com.freqgen.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.*
import com.freqgen.audio.Stage
import com.freqgen.audio.WavAnalysisReader
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.WAVEFORM_WINDOW_MS
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first

/** One instance per visible preview. Player and session commands run on main. */
internal class RecordingPlaybackController(
    private val app: FreqGenApplication,
    private val file: File,
    private val scope: CoroutineScope,
    private val waveformWindowMs: Int = WAVEFORM_WINDOW_MS,
) {
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }
        .build()
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pause()
        }
    }
    private lateinit var player: MediaPlayer
    private var playback: Job? = null
    private var reserved = false
    private var seeking = false
    var ready by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var duration by mutableIntStateOf(0)
        private set
    var position by mutableIntStateOf(0)
        private set
    var seekPosition by mutableStateOf<Float?>(null)
    val meterOffset = app.recordings.meterOffset(file)
    var level by mutableStateOf<com.freqgen.dsp.LevelReading?>(null)
        private set
    var frame by mutableStateOf<InputFrame?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var analysisError by mutableStateOf<String?>(null)
        private set

    fun open() {
        player = MediaPlayer()
        app.registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        try {
            player.setAudioAttributes(attributes)
            file.inputStream().use { player.setDataSource(it.fd) }
            player.setOnPreparedListener {
                duration = it.duration.coerceAtLeast(0)
                ready = true
            }
            player.setOnCompletionListener {
                position = duration
                seeking = false
                releaseSession()
            }
            player.setOnSeekCompleteListener {
                position = it.currentPosition
                seeking = false
            }
            player.setOnErrorListener { _, _, _ ->
                ready = false
                error = "无法播放此录音"
                releaseSession()
                true
            }
            player.prepareAsync()
        } catch (_: IOException) {
            error = "无法打开此录音"
        } catch (_: RuntimeException) {
            error = "无法打开此录音"
        }
    }

    private fun releaseSession() {
        playback?.cancel()
        playing = false
        if (reserved) {
            manager.abandonAudioFocusRequest(focus)
            app.sessions.endPreview()
            reserved = false
        }
    }

    fun pause() {
        if (playing) {
            player.pause()
            if (!seeking) position = player.currentPosition
        }
        releaseSession()
    }

    fun toggle() {
        if (reserved) return pause()
        if (!ready) return
        if (!app.sessions.reservePreview()) {
            error = "请先结束采集"
            return
        }
        reserved = true
        playback = scope.launch {
            try {
                Playback.stop(app)
                app.audio.session.first { it.stage == Stage.IDLE || it.stage == Stage.FAILED }
                if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    error = "当前无法播放，请稍后重试"
                    releaseSession()
                    return@launch
                }
                error = null
                if (position >= duration) position = 0
                player.start()
                playing = true
                while (isActive) {
                    if (!seeking) position = player.currentPosition
                    delay(50)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                error = "无法播放此录音"
                releaseSession()
            }
        }
    }

    fun finishSeek() {
        val target = seekPosition?.toInt() ?: return
        seekPosition = null
        if (!ready) return
        position = target
        seeking = true
        player.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
    }

    suspend fun analyze() {
        try {
            withContext(Dispatchers.IO) {
                WavAnalysisReader(file, waveformWindowMs).use { wav ->
                    snapshotFlow { seekPosition?.toInt() ?: position }.conflate().collect { time ->
                        val next = wav.frameAt(time)
                        val reading = wav.level
                        withContext(Dispatchers.Main.immediate) {
                            frame = next
                            level = reading
                        }
                    }
                }
            }
        } catch (_: IOException) {
            analysisError = "无法分析此录音"
        }
    }

    fun close() {
        app.unregisterReceiver(noisy)
        ready = false
        player.release()
        releaseSession()
    }
}
