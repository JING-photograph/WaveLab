package com.freqgen.app

import com.freqgen.audio.AudioEngine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreqMathTest {
    @Test
    fun progressEndpoints() {
        assertEquals(0f, freqToProgress(AudioEngine.MIN_FREQ), 0.0001f)
        assertEquals(1f, freqToProgress(AudioEngine.MAX_FREQ), 0.0001f)
    }

    @Test
    fun progressClampsOutOfRange() {
        assertEquals(0f, freqToProgress(1.0), 0.0001f)
        assertEquals(1f, freqToProgress(50000.0), 0.0001f)
    }

    @Test
    fun roundTripNearOneKilohertz() {
        val hz = progressToFreq(freqToProgress(1000.0))
        assertEquals(1000.0, hz, 0.2)
    }

    @Test
    fun scrollSpeedFollowsFrequency() {
        assertEquals(10f, waveformScrollCyclesPerSec(AudioEngine.MIN_FREQ), 0.01f)
        assertEquals(30f, waveformScrollCyclesPerSec(AudioEngine.MAX_FREQ), 0.01f)
        assertTrue(
            waveformScrollCyclesPerSec(1000.0) > waveformScrollCyclesPerSec(100.0)
        )
    }

    @Test
    fun labels() {
        assertEquals("1000.0 Hz", formatFreq(1000.0))
        assertEquals("-24.0 dBFS", formatDb(-24.0))
        assertEquals("+10", stepLabel(10.0))
        assertEquals("\u221210", stepLabel(-10.0))
        assertEquals("100 Hz", presetLabel(100.0))
        assertEquals("1 kHz", presetLabel(1000.0))
        assertEquals("10 kHz", presetLabel(10000.0))
    }
}
