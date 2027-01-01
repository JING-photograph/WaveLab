package com.freqgen.dsp

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class WaveformHistoryTest {
    private val window5s = 48000 * 5

    @Test fun envelopeMatchesBruteForceAndKeepsPeaks() {
        val rate = 48000
        val capacity = 5 * rate
        val history = WaveformHistory(rate, capacity)
        val total = ShortArray(400_000) { i -> ((i * 37) % 65535 - 32768).toShort() }
        history.append(total, 0, total.size)
        val columns = 100
        val end = 400_000L
        val envelope = history.envelope(columns, end)!!
        assertEquals(0, envelope.validFrom)
        val windowSamples = 5 * rate
        val nominalStart = end - windowSamples
        for (c in 0 until columns) {
            val start = maxOf(0L, nominalStart + c.toLong() * windowSamples / columns)
            val stop = minOf(end, nominalStart + (c + 1L) * windowSamples / columns)
            var mn = Short.MAX_VALUE
            var mx = Short.MIN_VALUE
            for (i in start until stop) {
                val value = total[i.toInt()]
                if (value < mn) mn = value
                if (value > mx) mx = value
            }
            assertEquals("col $c min", mn / 32768f, envelope.min[c], 0f)
            assertEquals("col $c max", mx / 32768f, envelope.max[c], 0f)
        }
    }

    @Test fun shortHistoryLeavesLeadingColumnsBlank() {
        val rate = 48000
        val history = WaveformHistory(rate, rate * 5)
        val samples = ShortArray(rate) { 16384 }
        history.append(samples, 0, samples.size)
        val envelope = history.envelope(100, rate.toLong(), 5000)!!
        // 1 s of data sits at the right 1/5 of a 5 s window.
        assertEquals(80, envelope.validFrom)
        for (i in 0 until 80) {
            assertEquals(0f, envelope.min[i], 0f)
            assertEquals(0f, envelope.max[i], 0f)
        }
        for (i in 80 until 100) {
            assertEquals(0.5f, envelope.min[i], 0f)
            assertEquals(0.5f, envelope.max[i], 0f)
        }
    }

    @Test fun ringWrapAndReadEndingAtPreserveOrder() {
        val rate = 48000
        val capacity = 1000
        val history = WaveformHistory(rate, capacity, blockSamples = 16)
        val samples = ShortArray(3500) { i -> (i * 7 - 12000).toShort() }
        history.append(samples, 0, samples.size)
        assertEquals(3500L, history.newestSample)
        assertEquals(2500L, history.oldestSample)
        val out = ShortArray(100)
        assertTrue(history.readEndingAt(3500L, out))
        for (i in 0 until 100) assertEquals(samples[3400 + i], out[i])
        val cached = ShortArray(200)
        assertTrue(history.readEndingAt(2700L, cached))
        for (i in 0 until 200) assertEquals(samples[2500 + i], cached[i])
        assertFalse(history.readEndingAt(100L, ShortArray(100)))
        assertFalse(history.readEndingAt(3500L, ShortArray(4500)))
        val copied = ShortArray(50)
        assertEquals(50, history.copyRange(3000L, copied, 0, 50))
        for (i in 0 until 50) assertEquals(samples[3000 + i], copied[i])
    }

    @Test fun clearAtAbsoluteSampleKeepsTimelineAndZeroPadsStart() {
        val rate = 44100
        val history = WaveformHistory(rate, rate * 5, blockSamples = 32)
        history.clear(44100L)
        val samples = ShortArray(500) { i -> (i * 3).toShort() }
        history.append(samples, 0, samples.size)
        assertEquals(44600L, history.newestSample)
        assertEquals(44100L, history.oldestSample)
        val out = ShortArray(500)
        assertTrue(history.readEndingAt(44600L, out))
        for (i in 0 until 500) assertEquals(samples[i], out[i])
        assertFalse(history.readEndingAt(44600L, ShortArray(4096)))
        val envelope = history.envelope(100, 44600L, 10)!!
        assertEquals(0, envelope.validFrom)
        assertTrue(envelope.max.maxOrNull()!! > 0f)
    }

    @Test fun zeroPadsOnlyBeforeFileStart() {
        val history = WaveformHistory(48000, 48000 * 5)
        val samples = ShortArray(500) { (it * 3).toShort() }
        history.append(samples, 0, samples.size)
        val out = ShortArray(4096)
        assertTrue(history.readEndingAt(500L, out))
        assertTrue(out.copyOfRange(0, 4096 - 500).all { it == 0.toShort() })
        for (i in 0 until 500) assertEquals(samples[i], out[4096 - 500 + i])
    }

    @Test fun unavailableEndReturnsNull() {
        val history = WaveformHistory(48000, 48000 * 5)
        history.append(ShortArray(100), 0, 100)
        assertNull(history.envelope(100, 101L))
        assertNull(history.envelope(100, -1L))
        val empty = history.envelope(100, 0L)!!
        assertEquals(100, empty.validFrom)
        assertTrue(abs(empty.min.maxOrNull() ?: 0f) == 0f)
    }

    @Test fun configurableWindowsScaleTheVisibleDuration() {
        for (rate in listOf(44100, 48000)) {
            for (windowMs in listOf(50, 500, 1250, 5000)) {
                val history = WaveformHistory(rate, rate * 5, blockSamples = 16)
                val samples = ShortArray(rate * 5) { 16384 }
                history.append(samples, 0, samples.size)
                val columns = 128
                val end = samples.size.toLong()
                val envelope = history.envelope(columns, end, windowMs)!!
                assertEquals(windowMs, envelope.windowMs)
                assertEquals(0, envelope.validFrom)
                assertTrue(envelope.min.all { it == 0.5f })
                assertTrue(envelope.max.all { it == 0.5f })

                val windowSamples = rate.toLong() * windowMs / 1000
                val nominalStart = end - windowSamples
                var expectedValid = columns
                for (i in 0 until columns) {
                    val colEnd = nominalStart + ((i + 1L) * windowSamples) / columns
                    if (colEnd > 0) {
                        expectedValid = i
                        break
                    }
                }
                assertTrue(expectedValid < columns)
                assertEquals("$rate $windowMs", expectedValid, envelope.validFrom)
                for (i in 0 until columns) {
                    val value = if (i < envelope.validFrom) 0f else 0.5f
                    assertEquals("min $rate $windowMs $i", value, envelope.min[i], 0f)
                    assertEquals("max $rate $windowMs $i", value, envelope.max[i], 0f)
                }
            }
        }
    }
}
