package com.freqgen.dsp

import kotlin.math.*

data class InputFrame(
    val sampleRate: Int,
    val waveform: FloatArray,
    val spectrum: FloatArray,
    val rms: Float,
    val peak: Float,
    val clipped: Boolean,
    val peakHz: Float?,
)

class InputSpectrum(private val rate: Int) {
    private val size = 4096
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / size) }
    private val gain = window.sum()
    private val real = DoubleArray(size)
    private val imaginary = DoubleArray(size)

    fun analyze(pcm: ShortArray): InputFrame {
        require(pcm.size == size)
        var energy = 0.0
        var peak = 0.0
        var fullScale = 0
        for (i in pcm.indices) {
            val reversed = Integer.reverse(i) ushr 20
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
                val angle = -2 * PI * j / width
                val cosine = cos(angle)
                val sine = sin(angle)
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
        val low = ceil(20.0 * size / rate).toInt()
        val high = min(size / 2 - 1, 20000 * size / rate)
        val floor = spectrum.sliceArray(low..high).apply { sort() }.let { it[it.size / 2] }
        val strongest = (low..high).filter {
            spectrum[it] > max(-90f, floor + 12f) &&
                spectrum[it] >= spectrum[it - 1] && spectrum[it] > spectrum[it + 1]
        }.maxByOrNull { spectrum[it] }
        val waveSize = (rate * 0.04).roundToInt()
        return InputFrame(
            rate, FloatArray(waveSize) { pcm[size - waveSize + it] / 32768f }, spectrum,
            db(sqrt(energy / size)), db(peak), fullScale >= 2,
            strongest?.let { it * rate.toFloat() / size },
        )
    }

    private fun db(amplitude: Double): Float =
        if (amplitude > 0) (20 * log10(amplitude)).toFloat() else Float.NEGATIVE_INFINITY
}
