package com.freqgen.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.InputSpectrum
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class MicrophoneFrame(val inputName: String, val frame: InputFrame)

object MicrophoneCapture {
    private val inputLock = Mutex()

    suspend fun removeInterruptedRecordings(directory: File) = withContext(Dispatchers.IO) {
        inputLock.withLock {
            directory.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("WaveLab-") && file.name.endsWith(".wav.partial")) {
                    file.delete()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun collect(
        audioManager: AudioManager,
        recordingTarget: () -> File? = { null },
        onFrame: suspend (MicrophoneFrame) -> Unit,
    ) {
        withContext(Dispatchers.IO) {
            inputLock.withLock {
                currentCoroutineContext().ensureActive()
                val source = if (audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true") {
                    MediaRecorder.AudioSource.UNPROCESSED
                } else {
                    MediaRecorder.AudioSource.VOICE_RECOGNITION
                }
                val record = sequenceOf(48000, 44100).firstNotNullOfOrNull { rate ->
                    val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    if (minimum <= 0) return@firstNotNullOfOrNull null
                    val candidate = AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum, 8192))
                    if (candidate.state == AudioRecord.STATE_INITIALIZED) candidate
                    else { candidate.release(); null }
                } ?: error("无法连接麦克风")
                var recording: WavRecording? = null
                var destination: File? = null
                try {
                    currentCoroutineContext().ensureActive()
                    record.startRecording()
                    check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "无法启动录音" }
                    val analyzer = InputSpectrum(record.sampleRate)
                    val window = ShortArray(4096)
                    var filled = 0
                    var lastRead = SystemClock.elapsedRealtime()
                    var lastFrame = 0L
                    var inputId: Int? = null
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val target = recordingTarget()
                        if (target != destination) {
                            val completed = recording
                            recording = null
                            completed?.finish(keep = true)
                            destination = target
                            recording = target?.let(::WavRecording)
                        }
                        val device = record.routedDevice
                        check(inputId == null || device?.id == inputId) { "输入设备已变化，请重新采集" }
                        if (inputId == null && device != null) {
                            inputId = device.id
                            filled = 0
                        }
                        if (Build.VERSION.SDK_INT >= 29) {
                            check(record.activeRecordingConfiguration?.isClientSilenced != true) {
                                "系统已暂停麦克风输入"
                            }
                        }
                        val count = record.read(window, filled, window.size - filled, AudioRecord.READ_NON_BLOCKING)
                        check(count >= 0) { "无法读取麦克风，请重试" }
                        val now = SystemClock.elapsedRealtime()
                        if (count == 0) {
                            check(now - lastRead < 1000) { "麦克风输入超时，请重试" }
                            delay(5)
                            continue
                        }
                        lastRead = now
                        try {
                            recording?.append(window, filled, count, record.sampleRate)
                        } catch (failure: IOException) {
                            throw IOException("录音已中断：${failure.message ?: "无法写入文件"}", failure)
                        }
                        filled += count
                        if (filled == window.size) {
                            if (now - lastFrame >= 50) {
                                onFrame(MicrophoneFrame(device?.productName?.toString() ?: "系统默认输入", analyzer.analyze(window)))
                                lastFrame = now
                            }
                            window.copyInto(window, endIndex = window.size, startIndex = 2048)
                            filled = 2048
                        }
                    }
                } finally {
                    try {
                        try {
                            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
                        } finally {
                            record.release()
                        }
                    } finally {
                        recording?.finish(keep = true)
                    }
                }
            }
        }
    }
}
