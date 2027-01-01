package com.freqgen.audio

import com.freqgen.wav.WavRecording

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavRecordingTest {
    @Test
    fun playbackWindowEndsAtCursorEvenNearStart() {
        for (rate in listOf(44100, 48000)) {
            val file = folder.root.resolve("$rate.wav")
            val pcm = ShortArray(8192)
            pcm[rate / 100] = 16384
            WavRecording(file).apply {
                append(pcm, 0, 4096, rate)
                append(pcm, 4096, 4096, rate)
                finish(true)
            }
            WavAnalysisReader(file).use { wav ->
                assertTrue(wav.frameAt(0).peak == Float.NEGATIVE_INFINITY)
                assertTrue(wav.frameAt(10).waveform.all { it == 0f })
                assertEquals(0.5f, wav.frameAt(20).waveform.max(), 0f)
                assertEquals(0f, wav.frameAt(60).waveform.max(), 0f)
            }
        }
    }

    @Test
    fun failedPublishKeepsRecoverablePcm() {
        val file = folder.root.resolve("blocked.wav")
        file.mkdir()
        file.resolve("occupied").writeText("x")
        val recording = WavRecording(file)
        recording.append(shortArrayOf(12, 34), 0, 2, 48000)
        assertTrue(runCatching { recording.finish(true) }.isFailure)
        assertEquals(48L, folder.root.resolve("blocked.wav.partial").length())
        file.resolve("occupied").delete()
        file.delete()
        WavRecording.recover(file)
        WavAnalysisReader(file).use { assertTrue(it.frameAt(1).peak.isFinite()) }
    }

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
            val beginning = wav.frameAt(85)
            val end = wav.frameAt(1000)
            assertEquals(sampleRate, beginning.sampleRate)
            assertEquals(1000f, beginning.peakHz ?: 0f, 12f)
            assertEquals(3000f, end.peakHz ?: 0f, 12f)
            assertTrue(beginning.rms.isFinite())
            assertTrue(beginning.waveform.isNotEmpty())
            assertEquals(1000f, wav.frameAt(85).peakHz ?: 0f, 12f)
        }
    }
}
