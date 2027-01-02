package com.freqgen.dsp

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SoundLevelMeterTest {
    @Test fun slowResponseAndGainAreIndependentOfReadSize() {
        for (rate in listOf(44100, 48000)) {
            val a = SoundLevelMeter(rate)
            val b = SoundLevelMeter(rate)
            val pcm = ShortArray(rate + 2) { if (it == 0 || it == rate + 1) Short.MAX_VALUE else 16384 }
            a.append(pcm, 1, rate)
            assertEquals(10 * log10(0.25 * (1 - exp(-1.0))), a.snapshot().slowDbfs!!, 1e-8)
            for (i in 0 until rate step 113) b.append(pcm, i + 1, minOf(rate - i, 113))
            assertEquals(a.snapshot(), b.snapshot())
            val half = ShortArray(rate) { 8192 }
            val c = SoundLevelMeter(rate)
            c.append(half, 0, rate)
            assertEquals(6.0206, a.snapshot().slowDbfs!! - c.snapshot().slowDbfs!!, 0.0001)
        }
    }

    @Test fun calibrationUsesExactDurationAndLinearEnergy() {
        for (rate in listOf(44100, 48000)) {
            val meter = SoundLevelMeter(rate)
            val tone = ShortArray(rate) { (16384 * sin(2 * PI * 1000 * it / rate)).roundToInt().toShort() }
            repeat(9) { meter.append(tone, 0, rate, 1) }
            meter.append(tone, 0, rate - 1, 1)
            assertNull(meter.snapshot().calibration!!.measuredDbfs)
            meter.append(tone, rate - 1, 1, 1)
            val result = meter.snapshot().calibration!!
            assertEquals(-9.0309, result.measuredDbfs!!, 0.001)
            assertEquals(94.0, result.offsetFor(94.0) + meter.snapshot().slowDbfs!!, 0.01)
            assertThrows(IllegalArgumentException::class.java) { result.offsetFor(Double.NaN) }
            meter.append(tone, 0, rate, 2)
            assertNull(meter.snapshot().calibration!!.measuredDbfs)
            meter.append(tone, 0, rate)
            assertNull(meter.snapshot().calibration)
        }
    }

    @Test fun calibrationAllowsUpToThreeDecibelsOfSpread() {
        // Relative to 10000, these amplitudes straddle 3 dB.
        for (amplitude in listOf(14125, 14126)) {
            val meter = SoundLevelMeter(8000)
            repeat(10) { second ->
                val samples = ShortArray(8000) { if (second == 9) amplitude.toShort() else 10000 }
                meter.append(samples, 0, samples.size, 1)
            }
            val result = meter.snapshot().calibration!!
            if (amplitude == 14125) assertNotNull(result.measuredDbfs)
            else assertEquals(MeterFault.UNSTABLE, result.fault)
        }
    }

    @Test fun silenceClippingAndUnstableInputRejectTrial() {
        val meter = SoundLevelMeter(48000)
        meter.append(ShortArray(4800), 0, 4800, 1)
        assertNull(meter.snapshot().slowDbfs)
        assertEquals(MeterFault.SILENCE, meter.snapshot().calibration!!.fault)
        meter.append(shortArrayOf(Short.MIN_VALUE), 0, 1, 2)
        assertEquals(MeterFault.CLIPPING, meter.snapshot().calibration!!.fault)
        assertNull(meter.snapshot().slowDbfs)
        meter.append(ShortArray(48000) { 100 }, 0, 48000, 3)
        meter.append(ShortArray(48000) { 200 }, 0, 48000, 3)
        assertEquals(MeterFault.UNSTABLE, meter.snapshot().calibration!!.fault)
        assertNull(meter.snapshot().calibration!!.measuredDbfs)
    }
}
