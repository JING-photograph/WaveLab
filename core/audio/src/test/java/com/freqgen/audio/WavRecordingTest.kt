package com.freqgen.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavRecordingTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun analyzesDifferentRegionsWhenSeekingThroughARecording() {
        val destination = folder.root.resolve("preview.wav")
        val sampleRate = 48000
        val recording = WavRecording(destination)
        for (frequency in listOf(1000, 3000)) {
            val samples = ShortArray(4096) { index ->
                (sin(2 * PI * frequency * index / sampleRate) * 12000).toInt().toShort()
            }
            recording.append(samples, 0, samples.size, sampleRate)
        }
        recording.finish(keep = true)

        WavAnalysisReader(destination).use { wav ->
            val beginning = wav.frameAt(0)
            val end = wav.frameAt(1000)
            assertEquals(sampleRate, beginning.sampleRate)
            assertEquals(1000f, beginning.peakHz ?: 0f, 12f)
            assertEquals(3000f, end.peakHz ?: 0f, 12f)
            assertTrue(beginning.rms.isFinite())
            assertTrue(beginning.waveform.isNotEmpty())
            assertEquals(1000f, wav.frameAt(0).peakHz ?: 0f, 12f)
        }
    }

    @Test
    fun writesOnlyNewSamplesAndUsesActualSampleRate() {
        val destination = folder.root.resolve("latest.wav")
        destination.writeText("previous recording")
        destination.resolveSibling("latest.wav.partial").writeBytes(ByteArray(4096))
        val recording = WavRecording(destination)
        recording.append(shortArrayOf(50, -32768, 32767, 50), 1, 2, 44100)
        recording.append(shortArrayOf(256), 0, 1, 44100)
        // A short write can leave trailing bytes after the last committed PCM frame.
        destination.resolveSibling("latest.wav.partial").appendBytes(byteArrayOf(1))
        recording.finish(keep = true)

        val data = destination.readBytes()
        assertEquals(50, data.size)
        val wav = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(data, 0, 4, Charsets.US_ASCII))
        assertEquals(42, wav.getInt(4))
        assertEquals("WAVE", String(data, 8, 4, Charsets.US_ASCII))
        assertEquals(1, wav.getShort(22).toInt())
        assertEquals(44100, wav.getInt(24))
        assertEquals(16, wav.getShort(34).toInt())
        assertEquals(6, wav.getInt(40))
        assertEquals(-32768, wav.getShort(44).toInt())
        assertEquals(32767, wav.getShort(46).toInt())
        assertEquals(256, wav.getShort(48).toInt())
    }

    @Test
    fun emptyAndDiscardedSessionsPreservePreviousRecording() {
        val destination = folder.root.resolve("latest.wav")
        WavRecording(destination).finish(keep = true)
        assertFalse(destination.exists())
        WavRecording(destination).apply {
            append(shortArrayOf(42), 0, 1, 48000)
            finish(keep = true)
        }
        WavRecording(destination).apply {
            append(shortArrayOf(100), 0, 1, 48000)
            finish(keep = false)
        }
        val wav = ByteBuffer.wrap(destination.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(42, wav.getShort(44).toInt())
        assertEquals(listOf("latest.wav"), folder.root.list()?.toList())
    }
}
