package com.freqgen.dsp

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SignalRendererTest {
    private fun samples(channel: Channel, rate: Int = 48000, frames: Int = 48000): FloatArray {
        val data = FloatArray(2 * frames)
        SignalRenderer(RenderPlan(left = channel, rate = rate)).render(data)
        return data
    }

    @Test fun legacySamplesAndBlockContinuity() {
        for (wave in Wave.entries) {
            val channel = Channel(wave = wave, db = 0.0)
            val full = samples(channel, frames = 1024)
            val split = SignalRenderer(RenderPlan(channel))
            val first = FloatArray(374)
            val rest = FloatArray(full.size - first.size)
            split.render(first)
            split.render(rest)
            assertArrayEquals(full, first + rest, 0f)
            for (i in full.indices step 2) assertEquals(full[i], full[i + 1], 0f)
            if (wave == Wave.SINE || wave == Wave.WHITE) {
                val pcm = ShortArray(full.size) { Math.round(full[it].toDouble() * 32767).toShort() }
                assertEquals(if (wave == Wave.WHITE) -660536095 else -2015232127, pcm.contentHashCode())
            }
        }
    }

    @Test fun rangesAndPitch() {
        for (rate in listOf(44100, 48000)) {
            for (wave in Wave.entries) for (hz in listOf(1.0, 1000.0, 20000.0)) {
                val data = samples(Channel(wave, hz, 0.0), rate, rate)
                assertTrue(data.all { it in -1f..1f })
                if (wave == Wave.SINE) {
                    val crossings = (2 until data.size step 2).count { data[it-2] <= 0 && data[it] > 0 }
                    assertEquals(hz, crossings.toDouble(), 1.0)
                    if (hz == 1000.0) assertTrue(abs(20 * log10(data.max().toDouble())) < 0.05)
                }
            }
        }
    }

    @Test fun invertAndSplitKeepsNoiseHistory() {
        for (wave in listOf(Wave.WHITE, Wave.PINK)) {
            val plan = RenderPlan(Channel(wave), route = Route.INVERTED)
            val reference = samples(plan.left, frames = 1024)
            val renderer = SignalRenderer(plan)
            val data = FloatArray(1024)
            renderer.render(data)
            renderer.update(plan.independent())
            renderer.render(data)
            for (i in data.indices step 2) {
                assertEquals(reference[1024 + i], data[i], 0f)
                assertEquals(0f, data[i] + data[i + 1], 0f)
            }
        }
    }

    @Test fun independentAndPhase() {
        val data = FloatArray(96000)
        val renderer = SignalRenderer(RenderPlan(Channel(db = 0.0), route = Route.PHASE))
        renderer.render(data)
        assertEquals(0f, data[data.size - 2], 0.0001f)
        assertEquals(1f, data.last(), 0.0001f)
        renderer.update(RenderPlan(Channel(muted = true), Channel(hz = 400.0), Route.INDEPENDENT))
        renderer.render(data)
        assertEquals(0f, data[data.size - 2], 0.0001f)
        val count = (24001 until data.size step 2).count { data[it-2] <= 0 && data[it] > 0 }
        assertEquals(300.0, count.toDouble(), 1.0)
    }

    @Test fun sweepBoundaries() {
        for (rate in listOf(44100,48000)) for (log in listOf(false,true)) {
            val sweep = Sweep(ms = 100, logarithmic = log, direction = Direction.RETURN,
                repeats = 2, gapMs = 100)
            val n = rate / 10
            assertEquals(20.0, sweep.frequency(0, rate), 0.001)
            assertEquals(20000.0, sweep.frequency(n - 1L, rate), 0.001)
            assertEquals(20.0, sweep.frequency(2L*n - 1, rate), 0.001)
            assertEquals(0.0, sweep.frequency(2L*n, rate), 0.0)
            val renderer = SignalRenderer(RenderPlan(Channel(Wave.SWEEP, sweep = sweep), rate = rate))
            val data = FloatArray(rate * 2)
            assertEquals(5 * n, renderer.render(data))
            assertEquals(0, renderer.render(data))
        }
    }

    @Test fun glideAndStepHaveDifferentTransients() {
        val start = RenderPlan(Channel(hz = 100.0))
        val a = SignalRenderer(start)
        val b = SignalRenderer(start)
        a.update(RenderPlan(), true)
        b.update(RenderPlan(), false)
        val x = FloatArray(1024)
        val y = FloatArray(1024)
        a.render(x)
        b.render(y)
        assertNotEquals(x[100], y[100])
    }

    @Test fun highFrequencySawReducesAliasedSecondHarmonic() {
        val data = samples(Channel(Wave.SAW, 16000.0, 0.0))
        val reference = samples(Channel(Wave.SAW, 17000.0, 0.0))
        assertTrue(data.max() > 0.1f)
        // 34 kHz folds to 14 kHz at 48 kHz.
        var sum = 0.0
        for (i in 24000 until 48000) sum += reference[2*i] * sin(2*PI*14000*i/48000)
        assertTrue(abs(sum * 2 / 24000) < 0.1)
    }

    @Test fun dutyIsExplicitAtBothRates() {
        for (rate in listOf(44100, 48000)) {
            val channel = Channel(Wave.SQUARE, 20000.0, duty = 0.01)
            assertTrue(runCatching { RenderPlan(channel, rate = rate) }.isFailure)
            val safe = channel.safeDuty(rate)
            assertEquals(if (rate == 44100) 0.46 else 0.42, safe.duty, 0.0001)
        }
    }

    @Test fun relinkCrossfadesFromOldRight() {
        val plan = RenderPlan(Channel(db = 0.0), route = Route.INVERTED).independent()
        val renderer = SignalRenderer(plan)
        val data = FloatArray(2 * 12006)
        renderer.render(data)
        val last = data.last()
        renderer.update(plan.copy(route = Route.LINKED))
        renderer.render(data)
        assertEquals(last, data[1], 0.15f)
        assertEquals(data[data.lastIndex - 1], data.last(), 0f)
    }

    @Test fun shortSweepsHaveEqualPeaksAcrossRepeats() {
        for (ms in listOf(1L, 5L, 10L)) {
            val sweep = Sweep(1000.0, 1000.0, ms, repeats = 2)
            val data = samples(Channel(Wave.SWEEP, db = 0.0, sweep = sweep), frames = ms.toInt()*96)
            val first = data.take(data.size/2).max()
            assertTrue(first > 0.95f)
            assertEquals(first, data.drop(data.size/2).max(), 0.001f)
        }
    }

    @Test fun hotSwitchToOneMillisecondSweep() {
        val renderer = SignalRenderer(RenderPlan())
        renderer.render(FloatArray(1024))
        val sweep = Sweep(1000.0, 1000.0, 1)
        renderer.update(RenderPlan(Channel(Wave.SWEEP, db = 0.0, sweep = sweep)))
        val data = FloatArray(96)
        assertEquals(48, renderer.render(data))
        assertTrue(data.max() > 0.95f)
        assertEquals(0f, data.last(), 0f)
    }

    @Test fun switchingBackRecoversBothChannels() {
        val plan = RenderPlan(Channel(), Channel(hz = 2000.0), Route.INDEPENDENT)
        for (base in listOf(false, true)) {
            val linked = plan.switch(Route.LINKED, base)
            assertEquals(if (base) plan.right else plan.left, linked.left)
            assertEquals(plan, linked.switch(Route.INDEPENDENT))
        }
    }

    @Test fun hotSwitchToInfiniteShortSweepPreservesFirstPeak() {
        val renderer = SignalRenderer(RenderPlan())
        renderer.render(FloatArray(1024))
        val sweep = Sweep(1000.0, 1000.0, 1, repeats = 0, gapMs = 10)
        renderer.update(RenderPlan(Channel(Wave.SWEEP, db = 0.0, sweep = sweep)))
        val data = FloatArray(96)
        renderer.render(data)
        assertTrue(data.max() > 0.95f)
        renderer.render(data)
        assertTrue(data.all { it == 0f })
    }

    @Test fun noiseSpectralBalance() {
        // Average 64 adjacent DFT bins around two centres three octaves apart.
        fun band(data: FloatArray, centre: Int): Double {
            var power = 0.0
            for (k in centre - 32 until centre + 32) {
                var real = 0.0
                var imag = 0.0
                for (i in 0 until 8192) {
                    val sample = data[2 * (i + 4096)]
                    val angle = 2 * PI * k * i / 8192
                    real += sample * cos(angle)
                    imag += sample * sin(angle)
                }
                power += real * real + imag * imag
            }
            return power
        }
        for (rate in listOf(44100, 48000)) {
            for (wave in listOf(Wave.WHITE, Wave.PINK)) {
                val data = samples(Channel(wave), rate)
                val ratio = band(data, 128) / band(data, 1024)
                if (wave == Wave.WHITE) assertTrue(ratio in 0.5..2.0)
                else assertTrue(ratio in 4.0..16.0)
            }
        }
    }
}
