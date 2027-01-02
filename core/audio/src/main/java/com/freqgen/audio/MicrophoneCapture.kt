package com.freqgen.audio

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import com.freqgen.dsp.LevelReading
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.AnalysisConfig
import com.freqgen.dsp.WAVEFORM_WINDOW_MS
import com.freqgen.wav.WavRecording
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class MeterInput(
    val type: Int, val name: String, val source: Int, val rate: Int, val channels: Int,
) {
    val builtIn get() = type == AudioDeviceInfo.TYPE_BUILTIN_MIC
    val sourceLabel get() = if (source == MediaRecorder.AudioSource.UNPROCESSED) "未处理" else "语音识别"
}

data class MicrophoneFrame(
    val inputName: String,
    val frame: InputFrame,
    val input: MeterInput?,
    val level: LevelReading,
)

object MicrophoneCapture {
    private val inputLock = Mutex()

    suspend fun recoverInterruptedRecordings(directory: File): Int = withContext(Dispatchers.IO) {
        inputLock.withLock {
            var failed = 0
            directory.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("WaveLab-") && file.name.endsWith(".wav.partial")) {
                    try {
                        WavRecording.recover(file.resolveSibling(file.name.removeSuffix(".partial")))
                    } catch (_: IOException) {
                        failed++
                    }
                }
            }
            failed
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun collect(
        audioManager: AudioManager,
        recordingTarget: () -> File? = { null },
        waveformWindowMs: Int = WAVEFORM_WINDOW_MS,
        calibrationRequest: () -> Long = { 0L },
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
                try {
                    currentCoroutineContext().ensureActive()
                    record.startRecording()
                    check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "无法启动录音" }
                    val config = AnalysisConfig(record.sampleRate)
                    val pipeline = CapturePipeline(config, waveformWindowMs = waveformWindowMs)
                    pipeline.run(onFrame) {
                        try {
                            readInput(record, config, pipeline, recordingTarget, calibrationRequest)
                        } finally {
                            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
                        }
                    }
                } finally {
                    record.release()
                }
            }
        }
    }

    private suspend fun readInput(
        record: AudioRecord,
        config: AnalysisConfig,
        pipeline: CapturePipeline,
        recordingTarget: () -> File?,
        calibrationRequest: () -> Long,
    ) {
        val window = ShortArray(config.fftSize)
        var filled = 0
        var lastRead = SystemClock.elapsedRealtime()
        var lastFrame = 0L
        var inputId: Int? = null
        var input: MeterInput? = null
        while (true) {
            currentCoroutineContext().ensureActive()
            val device = record.routedDevice
            check(inputId == null || device?.id == inputId) { "输入设备已变化，请重新采集" }
            if (inputId == null && device != null) {
                inputId = device.id
                input = MeterInput(device.type, device.productName.toString(), record.audioSource, record.sampleRate, record.channelCount)
                pipeline.resetInput()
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
            pipeline.record(recordingTarget(), window, filled, count)
            pipeline.appendInput(window, filled, count, calibrationRequest())
            filled += count
            if (filled == window.size) {
                if (now - lastFrame >= 50) {
                    pipeline.analyze(input?.name ?: "系统默认输入", window, input)
                    lastFrame = now
                }
                window.copyInto(window, startIndex = config.hopSize)
                filled = window.size - config.hopSize
            }
        }
    }
}
