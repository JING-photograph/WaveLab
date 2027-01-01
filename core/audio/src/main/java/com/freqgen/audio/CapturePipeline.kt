package com.freqgen.audio

import com.freqgen.dsp.AnalysisConfig
import com.freqgen.dsp.InputSpectrum
import com.freqgen.dsp.WAVEFORM_COLUMNS
import com.freqgen.dsp.WAVEFORM_WINDOW_MS
import com.freqgen.dsp.WaveformHistory
import com.freqgen.dsp.emptyWaveformEnvelope
import com.freqgen.dsp.withWaveform
import com.freqgen.wav.WavRecording
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Single producer. Never suspend the microphone for disk, FFT or a slow UI. */
internal class CapturePipeline(
    private val config: AnalysisConfig,
    capacity: Int = 256,
    private val waveformWindowMs: Int = WAVEFORM_WINDOW_MS,
) {
    private data class Chunk(val file: File?, val pcm: ShortArray)
    private data class Window(val name: String, val pcm: ShortArray)
    private val chunks = Channel<Chunk>(capacity)
    private val windows = Channel<Window>(Channel.CONFLATED)
    private var destination: File? = null
    private val historyLock = Any()
    private val history = WaveformHistory(
        config.sampleRate,
        capacitySamples = (config.sampleRate.toLong() * waveformWindowMs / 1000).toInt().coerceAtLeast(1),
    )

    /** Appended for every microphone read; never throttled by the FFT cadence. */
    fun appendWaveform(samples: ShortArray, offset: Int, count: Int) {
        if (count <= 0) return
        synchronized(historyLock) { history.append(samples, offset, count) }
    }

    fun record(file: File?, samples: ShortArray, offset: Int, count: Int) {
        if (file == null && destination == null) return
        val data = if (file == null) ShortArray(0) else samples.copyOfRange(offset, offset + count)
        if (!chunks.trySend(Chunk(file, data)).isSuccess) {
            throw IOException("录音缓冲区已满，录音已中断")
        }
        destination = file
    }

    fun analyze(name: String, samples: ShortArray) {
        windows.trySend(Window(name, samples.copyOf()))
    }

    suspend fun run(onFrame: suspend (MicrophoneFrame) -> Unit, read: suspend () -> Unit) = coroutineScope {
        // Enter the drain loop before read starts, even if the owner cancels immediately.
        launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable + Dispatchers.IO) { writeChunks() }
        }
        val analysis = launch(Dispatchers.Default) {
            val spectrum = InputSpectrum(config)
            for (window in windows) {
                val result = spectrum.analyze(window.pcm)
                val waveform = synchronized(historyLock) {
                    history.envelope(WAVEFORM_COLUMNS, windowMs = waveformWindowMs)
                } ?: emptyWaveformEnvelope(WAVEFORM_COLUMNS, waveformWindowMs)
                onFrame(MicrophoneFrame(window.name, result.withWaveform(waveform)))
            }
        }
        try {
            read()
        } finally {
            chunks.close()
            windows.close()
            analysis.cancel()
        }
    }

    private suspend fun writeChunks() {
        var active: File? = null
        var writer: WavRecording? = null
        try {
            for (chunk in chunks) {
                if (active != chunk.file) {
                    val previous = writer
                    writer = null
                    previous?.finish(true)
                    active = chunk.file
                    writer = active?.let(::WavRecording)
                }
                writer?.append(chunk.pcm, 0, chunk.pcm.size, config.sampleRate)
            }
        } finally {
            writer?.finish(true)
        }
    }
}
