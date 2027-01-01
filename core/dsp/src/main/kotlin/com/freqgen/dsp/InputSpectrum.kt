package com.freqgen.dsp

import kotlin.math.*

data class AnalysisConfig(val sampleRate: Int, val fftSize: Int = 4096) {
    init {
        require(sampleRate == 44100 || sampleRate == 48000)
        require(fftSize in 2048..65536 && fftSize.countOneBits() == 1)
    }
    val binHz = sampleRate.toFloat() / fftSize
    val hopSize = fftSize / 2
}

data class SpectrumResult(
    val config: AnalysisConfig,
    val spectrum: FloatArray,
    val rms: Float,
    val peak: Float,
    val clipped: Boolean,
    val peakHz: Float?,
)

data class InputFrame(
    val config: AnalysisConfig,
    val waveform: WaveformEnvelope,
    val spectrum: FloatArray,
    val rms: Float,
    val peak: Float,
    val clipped: Boolean,
    val peakHz: Float?,
) {
    val sampleRate get() = config.sampleRate
}

fun SpectrumResult.withWaveform(waveform: WaveformEnvelope) = InputFrame(
    config, waveform, spectrum, rms, peak, clipped, peakHz,
)

/** Mutable FFT workspace. Use one instance per analysis worker. */
class InputSpectrum(private val config: AnalysisConfig) {
    constructor(rate: Int) : this(AnalysisConfig(rate))

    private val rate = config.sampleRate
    private val size = config.fftSize
    private val reverse = IntArray(size) { Integer.reverse(it) ushr (32 - size.countTrailingZeroBits()) }
    private val cosines = DoubleArray(size / 2) { cos(-2 * PI * it / size) }
    private val sines = DoubleArray(size / 2) { sin(-2 * PI * it / size) }
    private val low = ceil(20.0 * size / rate).toInt()
    private val high = min(size / 2 - 1, 20000 * size / rate)
    private val noiseBins = FloatArray(high - low + 1)
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / size) }
    private val gain = window.sum()
    private val real = DoubleArray(size)
    private val imaginary = DoubleArray(size)

    fun analyze(pcm: ShortArray): SpectrumResult {
        require(pcm.size == size)
        var energy = 0.0
        var peak = 0.0
        var fullScale = 0
        for (i in pcm.indices) {
            val reversed = reverse[i]
            val sample = pcm[i] / 32768.0
            real[reversed] = sample * window[i]
            imaginary[reversed] = 0.0
            energy += sample * sample
            peak = max(peak, abs(sample))
            if (pcm[i] == Short.MIN_VALUE || pcm[i] == Short.MAX_VALUE) fullScale++
        }
        var width = 2
        while (width <= size) {
            val half = width / 2
            for (j in 0 until half) {
                val index = j * (size / width)
                val cosine = cosines[index]
                val sine = sines[index]
                for (even in j until size step width) {
                    val odd = even + half
                    val r = real[odd] * cosine - imaginary[odd] * sine
                    val im = real[odd] * sine + imaginary[odd] * cosine
                    real[odd] = real[even] - r
                    imaginary[odd] = imaginary[even] - im
                    real[even] += r
                    imaginary[even] += im
                }
            }
            width *= 2
        }
        val spectrum = FloatArray(size / 2 + 1) { bin ->
            val scale = if (bin == 0 || bin == size / 2) 1.0 else sqrt(2.0)
            db(hypot(real[bin], imaginary[bin]) * scale / gain)
        }
        spectrum.copyInto(noiseBins, startIndex = low, endIndex = high + 1)
        noiseBins.sort()
        val threshold = max(-90f, noiseBins[noiseBins.size / 2] + 12f)
        var strongest = -1
        for (i in low..high) {
            if (spectrum[i] > threshold && spectrum[i] >= spectrum[i - 1] &&
                spectrum[i] > spectrum[i + 1] && (strongest < 0 || spectrum[i] > spectrum[strongest])) {
                strongest = i
            }
        }
        return SpectrumResult(
            config, spectrum, db(sqrt(energy / size)), db(peak), fullScale >= 2,
            if (strongest < 0) null else strongest * config.binHz,
        )
    }

    private fun db(amplitude: Double): Float =
        if (amplitude > 0) (20 * log10(amplitude)).toFloat() else Float.NEGATIVE_INFINITY
}
