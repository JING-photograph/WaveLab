package com.freqgen.audio

import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.InputSpectrum
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Random access for the PCM WAV format written by [WavRecording]. */
class WavAnalysisReader(file: File) : Closeable {
    private val input = RandomAccessFile(file, "r")
    private val samples = ShortArray(4096)
    private val bytes = ByteArray(samples.size * 2)
    private val pcm = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    private val rate: Int
    private val sampleCount: Long
    private val spectrum: InputSpectrum

    init {
        try {
            val header = ByteArray(44)
            input.readFully(header)
            val values = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            rate = values.getInt(24)
            val dataSize = values.getInt(40).toLong() and 0xffff_ffffL
            if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF" ||
                String(header, 8, 8, Charsets.US_ASCII) != "WAVEfmt " ||
                String(header, 36, 4, Charsets.US_ASCII) != "data" ||
                values.getInt(16) != 16 || values.getShort(20).toInt() != 1 ||
                values.getShort(22).toInt() != 1 || values.getShort(34).toInt() != 16 ||
                rate !in listOf(44100, 48000) || dataSize < 2 || dataSize % 2 != 0L ||
                dataSize > input.length() - header.size
            ) {
                throw IOException("无法分析此 WAV 文件")
            }
            sampleCount = dataSize / 2
            spectrum = InputSpectrum(rate)
        } catch (failure: IOException) {
            input.close()
            throw failure
        }
    }

    fun frameAt(milliseconds: Int): InputFrame {
        val end = (milliseconds.coerceAtLeast(0).toLong() * rate / 1000)
            .coerceIn(minOf(samples.size.toLong(), sampleCount), sampleCount)
        val count = minOf(samples.size.toLong(), end).toInt()
        val offset = samples.size - count
        input.seek(44 + (end - count) * 2)
        input.readFully(bytes, 0, count * 2)
        samples.fill(0, toIndex = offset)
        pcm.position(0)
        pcm.get(samples, offset, count)
        return spectrum.analyze(samples)
    }

    override fun close() = input.close()
}
