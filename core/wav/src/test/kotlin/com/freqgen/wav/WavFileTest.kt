package com.freqgen.wav

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavFileTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun interruptedHeaderAndOddTailRecoverOnlyCompleteSamples() {
        val file = folder.root.resolve("a.wav")
        WavRecording(file).apply {
            append(shortArrayOf(123, -321), 0, 2, 48000)
            finish(true)
        }
        val raw = file.readBytes()
        raw.fill(0, 40, 44)
        val destination = folder.root.resolve("b.wav")
        val partial = folder.root.resolve("b.wav.partial")
        partial.writeBytes(raw + byteArrayOf(42))
        WavRecording.recover(destination)
        assertFalse(partial.exists())
        WavPcmReader(destination).use {
            assertEquals(2L, it.sampleCount)
            val out = ShortArray(4)
            it.readEndingAt(40, out)
            assertArrayEquals(shortArrayOf(0, 0, 123, -321), out)
        }
    }

    @Test fun rangeReadDoesNotPadAndHonorsOffset() {
        val file = folder.root.resolve("range.wav")
        WavRecording(file).apply {
            append(shortArrayOf(100, 200, 300, 400, 500), 0, 5, 44100)
            finish(true)
        }
        WavPcmReader(file).use { wav ->
            val dest = ShortArray(8) { 9 }
            assertEquals(3, wav.readRange(2, dest, destOffset = 1, count = 6))
            assertArrayEquals(shortArrayOf(9, 300, 400, 500, 9, 9, 9, 9), dest)
            val after = ShortArray(4) { 8 }
            assertEquals(0, wav.readRange(5, after, 0, 4))
            assertArrayEquals(shortArrayOf(8, 8, 8, 8), after)
            assertEquals(2, wav.readRange(3, after, 2, 2))
            assertArrayEquals(shortArrayOf(8, 8, 400, 500), after)
            assertEquals(0, wav.readRange(99, after, 0, 2))
        }
    }

    @Test fun recoveryPreservesConflictsAndInvalidFiles() {
        val file = folder.root.resolve("a.wav")
        val partial = folder.root.resolve("a.wav.partial")
        val data = ByteArray(64) { 1 }
        partial.writeBytes(data)
        file.writeText("prior")
        assertThrows(IOException::class.java) { WavRecording.recover(file) }
        assertEquals("prior", file.readText())
        file.delete()
        assertThrows(IOException::class.java) { WavRecording.recover(file) }
        assertArrayEquals(data, partial.readBytes())
    }

    @Test fun writerCannotMixRatesOrReopenAfterCommit() {
        val file = folder.root.resolve("a.wav")
        val writer = WavRecording(file)
        writer.append(shortArrayOf(1), 0, 1, 48000)
        assertThrows(IllegalArgumentException::class.java) { writer.append(shortArrayOf(2), 0, 1, 44100) }
        writer.finish(true)
        assertThrows(IllegalStateException::class.java) { writer.append(shortArrayOf(3), 0, 1, 48000) }
        assertEquals(46L, file.length())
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
