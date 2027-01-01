package com.freqgen.dsp

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class InputSpectrumTest {
    @Test
    fun spectrumCarriesItsOwnFrequencyScale() {
        val config = AnalysisConfig(48000, 8192)
        val pcm = ShortArray(config.fftSize) { (16000 * sin(2 * PI * 256 * it / config.fftSize)).toInt().toShort() }
        val frame = InputSpectrum(config).analyze(pcm)
        assertEquals(1500f, frame.peakHz!!, 0.01f)
        assertEquals(config.binHz * 256, frame.peakHz!!, 0f)
        assertEquals(1920, frame.waveform.size)
        assertTrue(runCatching { AnalysisConfig(48000, 3000) }.isFailure)
    }

    @Test
    fun measuresAnExactBinAtBothSampleRates() {
        for (rate in listOf(44100, 48000)) {
            val pcm = ShortArray(4096) { (16384 * sin(2 * PI * 100 * it / 4096)).roundToInt().toShort() }
            val frame = InputSpectrum(rate).analyze(pcm)
            assertEquals(100 * rate / 4096f, frame.peakHz ?: -1f, 0.01f)
            assertEquals(-9.03f, frame.rms, 0.1f)
            assertEquals(-9.03f, frame.spectrum[100], 0.1f)
            assertFalse(frame.clipped)
        }
    }

    @Test
    fun detectsNonConsecutiveClippingAndRejectsSilenceAsAPeak() {
        val analyzer = InputSpectrum(48000)
        val silence = analyzer.analyze(ShortArray(4096))
        assertNull(silence.peakHz)
        assertFalse(silence.clipped)
        val cycle = shortArrayOf(0, Short.MAX_VALUE, 0, Short.MIN_VALUE)
        assertTrue(analyzer.analyze(ShortArray(4096) { cycle[it % 4] }).clipped)
    }
}
