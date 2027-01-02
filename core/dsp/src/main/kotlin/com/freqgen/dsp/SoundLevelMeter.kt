package com.freqgen.dsp

import kotlin.math.exp
import kotlin.math.log10

const val MAX_CALIBRATION_SPREAD_DB = 3

enum class MeterFault { SILENCE, CLIPPING, UNSTABLE }

data class CalibrationReading(
    val id: Long,
    val progress: Float,
    val fault: MeterFault?,
    val measuredDbfs: Double?,
) {
    fun offsetFor(reference: Double): Double {
        require(reference.isFinite() && reference in 0.0..180.0)
        return reference - checkNotNull(measuredDbfs)
    }
}

data class LevelReading(
    val slowDbfs: Double?,
    val warmingUp: Boolean,
    val fault: MeterFault?,
    val calibration: CalibrationReading?,
)

/**
 * Unweighted mono PCM16, Slow time constant 1 s. Owned by the capture loop.
 * Feed only newly read samples, independent of FFT overlap or UI refresh.
 */
class SoundLevelMeter(private val rate: Int) {
    init { require(rate in 8000..192000) }

    private val alpha = 1.0 - exp(-1.0 / rate)
    private var energy = 0.0
    private var elapsed = 0
    private var clipHold = 0
    private var zeros = 0
    private var trial: Trial? = null

    /** A new nonzero request starts a fresh ten-second measurement. Zero cancels. */
    fun append(pcm: ShortArray, offset: Int, count: Int, request: Long = 0) {
        require(offset in 0..pcm.size && count in 0..(pcm.size - offset))
        if ((trial?.id ?: 0L) != request) trial = if (request == 0L) null else Trial(request)
        val current = trial
        for (i in offset until offset + count) {
            val value = pcm[i]
            val x = value / 32768.0
            val power = x * x
            energy += alpha * (power - energy)
            if (elapsed < rate * 5) elapsed++
            val clipped = value == Short.MAX_VALUE || value == Short.MIN_VALUE
            if (clipped) clipHold = rate else if (clipHold > 0) clipHold--
            zeros = if (value.toInt() == 0) minOf(rate, zeros + 1) else 0
            current?.add(power, clipped, zeros >= rate / 10)
        }
    }

    fun snapshot(): LevelReading {
        val fault = when {
            clipHold > 0 -> MeterFault.CLIPPING
            zeros >= rate / 10 || energy <= 0.0 -> MeterFault.SILENCE
            else -> null
        }
        return LevelReading(
            if (fault == null) 10 * log10(energy) else null,
            elapsed < rate * 5, fault, trial?.snapshot(),
        )
    }

    private inner class Trial(val id: Long) {
        private var samples = 0
        private var total = 0.0
        private var block = 0.0
        private var minDb = Double.POSITIVE_INFINITY
        private var maxDb = Double.NEGATIVE_INFINITY
        private var fault: MeterFault? = null

        fun add(power: Double, clipped: Boolean, silent: Boolean) {
            if (samples == rate * 10 || fault != null) return
            if (clipped || silent) {
                fault = if (clipped) MeterFault.CLIPPING else MeterFault.SILENCE
                return
            }
            samples++
            block += power
            if (samples % rate == 0) {
                val db = 10 * log10(block / rate)
                minDb = minOf(minDb, db)
                maxDb = maxOf(maxDb, db)
                if (maxDb - minDb > MAX_CALIBRATION_SPREAD_DB) fault = MeterFault.UNSTABLE
                total += block
                block = 0.0
            }
        }

        fun snapshot() = CalibrationReading(
            id, samples.toFloat() / (10 * rate), fault,
            if (fault == null && samples == rate * 10) 10 * log10(total / samples) else null,
        )
    }
}
