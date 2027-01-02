package com.freqgen.audio

import com.freqgen.dsp.WAVEFORM_COLUMNS
import com.freqgen.wav.WavRecording
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavAnalysisReaderTest {
    @get:Rule val folder = TemporaryFolder()

    private fun write(fileName: String, rate: Int, samples: ShortArray): java.io.File {
        val file = folder.root.resolve(fileName)
        WavRecording(file).apply {
            var position = 0
            while (position < samples.size) {
                val count = minOf(4096, samples.size - position)
                append(samples, position, count, rate)
                position += count
            }
            finish(true)
        }
        return file
    }

    @Test fun playbackMeterTracksPcmAcrossSeeksAndWindowSizes() {
        val rate = 48000
        val samples = ShortArray(rate * 12) { if (it < rate) 16384 else 8192 }
        val file = write("meter.wav", rate, samples)
        for (window in listOf(50, 5000)) {
            WavAnalysisReader(file, window).use { wav ->
                wav.frameAt(0)
                assertNull(wav.level)
                wav.frameAt(500)
                wav.frameAt(1000)
                val first = wav.level
                assertEquals(-8.0126, first!!.slowDbfs!!, 0.001)
                wav.frameAt(12000)
                assertEquals(-12.0412, wav.level!!.slowDbfs!!, 0.001)
                wav.frameAt(1000)
                assertEquals(first, wav.level)
                wav.frameAt(0)
                assertNull(wav.level)
            }
        }
    }

    @Test fun fiveSecondWindowSlidesAndAddsBaseBandOnlyWhenNeeded() {
        val rate = 48000
        val samples = ShortArray(rate * 10)
        samples[rate * 3] = 16384
        val file = write("window.wav", rate, samples)
        WavAnalysisReader(file).use { wav ->
            val atOne = wav.frameAt(1000)
            assertEquals(WAVEFORM_COLUMNS - 205, atOne.waveform.validFrom)
            val atEight = wav.frameAt(8000)
            assertEquals(0.5f, atEight.waveform.max.maxOrNull() ?: 0f, 0f)
            val atNine = wav.frameAt(9000)
            assertEquals(0f, atNine.waveform.max.maxOrNull() ?: 0f, 0f)
            assertTrue(atNine.waveform.validFrom < WAVEFORM_COLUMNS)
        }
    }

    @Test fun incrementalPlaybackMatchesFreshReader() {
        val rate = 48000
        val samples = ShortArray(rate * 7) { i -> (((i * 13) % 4001) - 2000).toShort() }
        val file = write("incremental.wav", rate, samples)
        val sequential = WavAnalysisReader(file).use { wav ->
            var frame = wav.frameAt(0)
            var t = 0
            while (t <= 7000) {
                frame = wav.frameAt(t)
                t += 250
            }
            frame
        }
        val fresh = WavAnalysisReader(file).use { it.frameAt(7000) }
        assertArrayEquals(fresh.waveform.min, sequential.waveform.min, 0f)
        assertArrayEquals(fresh.waveform.max, sequential.waveform.max, 0f)
        assertEquals(fresh.waveform.validFrom, sequential.waveform.validFrom)
        assertEquals(fresh.rms, sequential.rms, 0f)
        assertEquals(fresh.peak, sequential.peak, 0f)
        assertEquals(fresh.peakHz, sequential.peakHz)
    }

    @Test fun backwardSeekUsesCacheAndReloadsOutsideIt() {
        val rate = 48000
        val samples = ShortArray(rate * 15)
        samples[rate * 1] = 1000
        samples[rate * 4] = 4000
        samples[rate * 7] = 7000
        samples[rate * 9] = 9000
        samples[rate * 13] = 13000
        val file = write("seek.wav", rate, samples)
        WavAnalysisReader(file).use { wav ->
            wav.frameAt(12000)
            val cachedBack = wav.frameAt(8000)
            val freshBack = WavAnalysisReader(file).use { it.frameAt(8000) }
            assertArrayEquals(freshBack.waveform.max, cachedBack.waveform.max, 0f)
            assertTrue(cachedBack.waveform.max.maxOrNull()!! > 0f)
            val outside = wav.frameAt(2000)
            val freshOutside = WavAnalysisReader(file).use { it.frameAt(2000) }
            assertArrayEquals(freshOutside.waveform.min, outside.waveform.min, 0f)
            assertArrayEquals(freshOutside.waveform.max, outside.waveform.max, 0f)
            assertEquals(freshOutside.peakHz, outside.peakHz)
        }
    }

    @Test fun shortFileLeavesLeftBlankAndPositionZeroIsEmpty() {
        val rate = 44100
        val samples = ShortArray(rate) { 12000 }
        val file = write("short.wav", rate, samples)
        WavAnalysisReader(file).use { wav ->
            val atZero = wav.frameAt(0)
            assertEquals(WAVEFORM_COLUMNS, atZero.waveform.validFrom)
            assertTrue(atZero.waveform.min.all { it == 0f })
            val atHalf = wav.frameAt(500)
            assertTrue(atHalf.waveform.validFrom in 900..1024)
            assertTrue(atHalf.waveform.max.maxOrNull()!! > 0f)
        }
    }

    @Test fun configuredWindowControlsVisibleHistory() {
        val rate = 48000
        val samples = ShortArray(rate * 3)
        samples[rate * 2] = 16384
        val file = write("configured.wav", rate, samples)

        WavAnalysisReader(file, 50).use { wav ->
            val atImpulse = wav.frameAt(2050)
            assertEquals(50, atImpulse.waveform.windowMs)
            assertEquals(0, atImpulse.waveform.validFrom)
            assertEquals(16384 / 32768f, atImpulse.waveform.max.maxOrNull() ?: 0f, 0f)
            val later = wav.frameAt(2100)
            assertEquals(0f, later.waveform.max.maxOrNull() ?: 0f, 0f)
            val early = wav.frameAt(30)
            assertEquals(410, early.waveform.validFrom)
            assertEquals(0f, early.waveform.max.maxOrNull() ?: 0f, 0f)
        }

        WavAnalysisReader(file, 500).use { wav ->
            val early = wav.frameAt(100)
            assertEquals(500, early.waveform.windowMs)
            assertEquals(WAVEFORM_COLUMNS - 205, early.waveform.validFrom)
            assertEquals(16384 / 32768f, wav.frameAt(2100).waveform.max.maxOrNull() ?: 0f, 0f)
            assertEquals(0f, wav.frameAt(2600).waveform.max.maxOrNull() ?: 0f, 0f)
        }
    }

    @Test fun incrementalPlaybackMatchesFreshReaderForConfiguredWindows() {
        val rate = 44100
        val samples = ShortArray(rate * 6) { i -> (((i * 17) % 3001) - 1500).toShort() }
        val file = write("incremental-configured.wav", rate, samples)
        for (windowMs in listOf(50, 500, 1250, 5000)) {
            val sequential = WavAnalysisReader(file, windowMs).use { wav ->
                var frame = wav.frameAt(0)
                var t = 0
                while (t <= 6000) {
                    frame = wav.frameAt(t)
                    t += 250
                }
                frame
            }
            val fresh = WavAnalysisReader(file, windowMs).use { it.frameAt(6000) }
            assertEquals(windowMs, sequential.waveform.windowMs)
            assertArrayEquals(fresh.waveform.min, sequential.waveform.min, 0f)
            assertArrayEquals(fresh.waveform.max, sequential.waveform.max, 0f)
            assertEquals(fresh.waveform.validFrom, sequential.waveform.validFrom)
        }
    }
}
