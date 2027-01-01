package com.freqgen.audio

import com.freqgen.dsp.AnalysisConfig
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.InputSpectrum
import com.freqgen.dsp.WAVEFORM_COLUMNS
import com.freqgen.dsp.WAVEFORM_WINDOW_MS
import com.freqgen.dsp.WaveformHistory
import com.freqgen.dsp.withWaveform
import com.freqgen.wav.WavPcmReader
import java.io.Closeable
import java.io.File
import java.io.IOException

/**
 * Random-access analysis for WaveLab WAV files. The waveform window is cached
 * together with a raw ring of at least 10 s so normal playback only reads new
 * samples and nearby seeks require no file I/O.
 */
class WavAnalysisReader(file: File, private val waveformWindowMs: Int = WAVEFORM_WINDOW_MS) : Closeable {
    init {
        require(waveformWindowMs > 0)
    }

    private val input = WavPcmReader(file)
    private val config = AnalysisConfig(input.sampleRate)
    private val samples = ShortArray(config.fftSize)
    private val spectrum = InputSpectrum(config)
    private val windowSamples = input.sampleRate.toLong() * waveformWindowMs / 1000
    private val cacheSamples = maxOf(input.sampleRate.toLong() * CACHE_SECONDS, windowSamples)
    private val history = WaveformHistory(input.sampleRate, cacheSamples.toInt())
    private val scratch = ShortArray(READ_CHUNK)
    private var cachedTarget = -1L
    private var cachedFrame: InputFrame? = null

    fun frameAt(milliseconds: Int, columns: Int = WAVEFORM_COLUMNS): InputFrame {
        val target = (milliseconds.toLong() * input.sampleRate / 1000)
            .coerceIn(0L, input.sampleCount)
        cachedFrame?.let { if (cachedTarget == target) return it }
        ensureCache(target)
        val envelope = history.envelope(columns, target, waveformWindowMs)
            ?: throw IOException("波形缓存不可用")
        if (!history.readEndingAt(target, samples)) {
            input.readEndingAt(target, samples)
        }
        val frame = spectrum.analyze(samples).withWaveform(envelope)
        cachedTarget = target
        cachedFrame = frame
        return frame
    }

    private fun ensureCache(target: Long) {
        val newest = history.newestSample
        val neededStart = maxOf(0L, target - windowSamples)
        if (target <= newest && neededStart >= history.oldestSample) return
        if (target > newest && target - newest <= cacheSamples) {
            appendRange(newest, target)
            return
        }
        val start = maxOf(0L, target - cacheSamples)
        history.clear(start)
        appendRange(start, target)
    }

    private fun appendRange(start: Long, end: Long) {
        var position = start
        while (position < end) {
            val want = minOf(scratch.size.toLong(), end - position).toInt()
            val got = input.readRange(position, scratch, 0, want)
            if (got <= 0) throw IOException("无法读取 WAV 数据")
            history.append(scratch, 0, got)
            position += got
        }
    }

    override fun close() = input.close()

    private companion object {
        const val CACHE_SECONDS = 10
        const val READ_CHUNK = 16_384
    }
}
