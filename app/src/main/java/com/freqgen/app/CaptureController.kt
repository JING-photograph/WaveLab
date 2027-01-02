package com.freqgen.app

import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.freqgen.audio.MicrophoneCapture
import com.freqgen.audio.MicrophoneFrame
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class CaptureStage { Idle, Starting, Monitoring, Recording, Stopping }

/** Owned by the analyzer page. Leaving it always stops microphone access. */
internal class CaptureController(private val app: FreqGenApplication, private val scope: CoroutineScope) {
    val calibration = MeterCalibration(app)
    var stage by mutableStateOf(CaptureStage.Idle)
        private set
    var latest by mutableStateOf<MicrophoneFrame?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val target = AtomicReference<File?>(null)
    private var job: Job? = null

    fun start(waveformWindowMs: Int) {
        if (stage != CaptureStage.Idle) return
        if (!app.sessions.beginCapture()) {
            error = "音频会话正在结束，请稍后重试"
            return
        }
        calibration.attach(null)
        stage = CaptureStage.Starting
        error = null
        latest = null
        job = scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                MicrophoneCapture.collect(
                    app.getSystemService(AudioManager::class.java),
                    target::get,
                    waveformWindowMs,
                    calibration::requestId,
                ) { frame ->
                    withContext(Dispatchers.Main.immediate) {
                        calibration.attach(frame.input)
                        latest = frame
                        if (stage == CaptureStage.Starting) stage = CaptureStage.Monitoring
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                error = if (failure.message?.contains("缓冲区") == true) failure.message else "录音中断，请到录音列表检查保存结果"
            } catch (failure: IllegalStateException) {
                error = failure.message ?: "无法读取麦克风"
                latest = null
            } catch (_: RuntimeException) {
                error = "无法读取麦克风，请重试"
                latest = null
            } finally {
                calibration.cancel()
                app.sessions.endCapture()
                target.set(null)
                stage = CaptureStage.Idle
            }
        }
    }

    fun toggleRecording() {
        when (stage) {
            CaptureStage.Monitoring -> {
                target.set(app.recordings.newFile(calibration.active?.offset))
                stage = CaptureStage.Recording
            }
            CaptureStage.Recording -> {
                target.set(null)
                stage = CaptureStage.Monitoring
            }
            else -> Unit
        }
    }

    fun stop() {
        if (stage == CaptureStage.Idle) return
        stage = CaptureStage.Stopping
        job?.cancel()
    }
}
