package com.freqgen.audio

import com.freqgen.dsp.AnalysisConfig
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.InputSpectrum
import com.freqgen.wav.WavPcmReader
import java.io.Closeable
import java.io.File

class WavAnalysisReader(file: File) : Closeable {
    private val input = WavPcmReader(file)
    private val config = AnalysisConfig(input.sampleRate)
    private val samples = ShortArray(config.fftSize)
    private val spectrum = InputSpectrum(config)

    fun frameAt(milliseconds: Int): InputFrame {
        input.readEndingAt(milliseconds.toLong() * config.sampleRate / 1000, samples)
        return spectrum.analyze(samples)
    }

    override fun close() = input.close()
}
