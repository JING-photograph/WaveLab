package com.freqgen.dsp

import kotlin.math.min

const val WAVEFORM_WINDOW_MS = 5000
const val WAVEFORM_COLUMNS = 1024
const val WAVEFORM_BLOCK_SAMPLES = 64

/** Down-sampled time-domain display data. Columns before [validFrom] are blank. */
data class WaveformEnvelope(
    val min: FloatArray,
    val max: FloatArray,
    val validFrom: Int = 0,
    val windowMs: Int = WAVEFORM_WINDOW_MS,
)

fun emptyWaveformEnvelope(columns: Int = WAVEFORM_COLUMNS, windowMs: Int = WAVEFORM_WINDOW_MS) =
    WaveformEnvelope(FloatArray(columns), FloatArray(columns), columns, windowMs)

/**
 * Bounded history of raw mono PCM16 samples with block min/max summaries.
 * Not thread-safe; callers guard concurrent access.
 */
class WaveformHistory(
    val sampleRate: Int,
    val capacitySamples: Int,
    private val blockSamples: Int = WAVEFORM_BLOCK_SAMPLES,
) {
    init {
        require(sampleRate == 44100 || sampleRate == 48000)
        require(capacitySamples > 0)
        require(blockSamples > 0)
    }

    private val samples = ShortArray(capacitySamples)
    private val blockCount = (capacitySamples + blockSamples - 1) / blockSamples + 1
    private val blockMin = ShortArray(blockCount)
    private val blockMax = ShortArray(blockCount)
    private var writePos = 0
    private var originSample = 0L

    var newestSample = 0L
        private set

    val oldestSample: Long
        get() = newestSample - min(newestSample - originSample, capacitySamples.toLong())

    /** Discards all data; absolute sample numbering restarts at [startSample]. */
    fun clear(startSample: Long = 0L) {
        require(startSample >= 0)
        originSample = startSample
        newestSample = startSample
        writePos = (startSample % capacitySamples).toInt()
    }

    fun append(pcm: ShortArray, offset: Int, count: Int) {
        require(offset >= 0 && count >= 0 && offset + count <= pcm.size)
        var wp = writePos
        var n = newestSample
        for (i in 0 until count) {
            val value = pcm[offset + i]
            samples[wp] = value
            wp++
            if (wp == capacitySamples) wp = 0
            val slot = ((n / blockSamples) % blockCount).toInt()
            if (n % blockSamples == 0L) {
                blockMin[slot] = value
                blockMax[slot] = value
            } else {
                if (value < blockMin[slot]) blockMin[slot] = value
                if (value > blockMax[slot]) blockMax[slot] = value
            }
            n++
        }
        writePos = wp
        newestSample = n
    }

    /**
     * Envelope of the window ending at [endSample] (exclusive), right-aligned in
     * [columns]; returns null when the requested window is older than the cache.
     */
    fun envelope(
        columns: Int = WAVEFORM_COLUMNS,
        endSample: Long = newestSample,
        windowMs: Int = WAVEFORM_WINDOW_MS,
    ): WaveformEnvelope? {
        require(columns > 0 && windowMs > 0)
        if (endSample < 0 || endSample > newestSample) return null
        val mins = FloatArray(columns)
        val maxs = FloatArray(columns)
        if (endSample == 0L) return WaveformEnvelope(mins, maxs, columns, windowMs)
        val windowSamples = sampleRate.toLong() * windowMs / 1000
        val windowStart = maxOf(0L, endSample - windowSamples)
        if (windowStart < oldestSample) return null
        val nominalStart = endSample - windowSamples
        var validFrom = columns
        for (i in 0 until columns) {
            val colStart = nominalStart + (i.toLong() * windowSamples) / columns
            val colEnd = nominalStart + ((i + 1).toLong() * windowSamples) / columns
            val start = maxOf(0L, colStart)
            val end = minOf(endSample, colEnd)
            if (end <= start) continue
            var mn = Int.MAX_VALUE
            var mx = Int.MIN_VALUE
            var pos = start
            while (pos < end) {
                val blockStart = (pos / blockSamples) * blockSamples
                val blockEnd = blockStart + blockSamples
                if (pos == blockStart && blockEnd <= end) {
                    val slot = ((pos / blockSamples) % blockCount).toInt()
                    val bmn = blockMin[slot].toInt()
                    val bmx = blockMax[slot].toInt()
                    if (bmn < mn) mn = bmn
                    if (bmx > mx) mx = bmx
                    pos = blockEnd
                } else {
                    val value = samples[(pos % capacitySamples).toInt()].toInt()
                    if (value < mn) mn = value
                    if (value > mx) mx = value
                    pos++
                }
            }
            if (validFrom == columns) validFrom = i
            mins[i] = mn / 32768f
            maxs[i] = mx / 32768f
        }
        return WaveformEnvelope(mins, maxs, validFrom, windowMs)
    }

    /** Copies up to [count] samples starting at [startSample]; returns copied count. */
    fun copyRange(startSample: Long, dest: ShortArray, destOffset: Int, count: Int): Int {
        require(destOffset >= 0 && count >= 0 && destOffset + count <= dest.size)
        val from = maxOf(startSample, oldestSample)
        val to = minOf(startSample + count, newestSample)
        val n = (to - from).toInt()
        if (n <= 0) return 0
        for (i in 0 until n) {
            dest[destOffset + i] = samples[((from + i) % capacitySamples).toInt()]
        }
        return n
    }

    /**
     * Fills [out] with samples ending at [endSample], zero-padding the left when
     * the file/window starts earlier. Returns false when the range is not cached.
     */
    fun readEndingAt(endSample: Long, out: ShortArray): Boolean {
        if (endSample < 0 || endSample > newestSample) return false
        val actual = minOf(out.size.toLong(), endSample).toInt()
        val from = endSample - actual
        if (actual > 0 && from < oldestSample) return false
        out.fill(0, 0, out.size - actual)
        if (actual > 0) {
            for (i in 0 until actual) {
                out[out.size - actual + i] = samples[((from + i) % capacitySamples).toInt()]
            }
        }
        return true
    }
}
