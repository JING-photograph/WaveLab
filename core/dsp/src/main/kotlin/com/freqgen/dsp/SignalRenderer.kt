package com.freqgen.dsp

import kotlin.math.*

/** Corrections at a discontinuity, and its integral at a triangle corner. */
private fun blep(t: Double, step: Double): Double {
    if (t < step) {
        val x = 1 - t / step
        return -x * x
    }
    if (t > 1 - step) {
        val x = 1 + (t - 1) / step
        return x * x
    }
    return 0.0
}

private fun blamp(t: Double, step: Double): Double {
    val x = 1 - min(t, 1 - t) / step
    return if (x > 0) x * x * x * step / 3 else 0.0
}

private fun cycle(x: Double) = x - floor(x)

private class Oscillator(private val rate: Int) {
    private val glide = 1 - exp(-1.0 / (rate * 0.020))
    private val ramp = 1 - exp(-1.0 / (rate * 0.004))
    private val pink = DoubleArray(7)
    private var seed = 0L
    private var phase = 0.0
    private var gain = 0.0
    private var hz = 0.0
    private var frame = 0L
    private lateinit var spec: Channel
    val finished get() = frame >= spec.length(rate)

    fun reset(channel: Channel) {
        spec = channel
        gain = if (channel.wave == Wave.SWEEP) channel.gain else 0.0
        phase = 0.0
        hz = channel.hz
        seed = channel.seed
        frame = 0
        pink.fill(0.0)
    }

    fun copyFrom(source: Oscillator) {
        spec = source.spec
        gain = source.gain
        phase = source.phase
        hz = source.hz
        seed = source.seed
        frame = source.frame
        source.pink.copyInto(pink)
    }

    fun configure(channel: Channel, smooth: Boolean) {
        if (channel.wave != spec.wave || channel.seed != spec.seed ||
            channel.wave == Wave.SWEEP && channel.sweep != spec.sweep) {
            reset(channel)
        } else {
            if (!smooth) hz = channel.hz
            spec = channel
        }
    }

    private fun noise(): Double {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        val white = (seed ushr 11).toDouble() / 4503599627370496.0 - 1.0
        if (spec.wave == Wave.WHITE) return white
        // Paul Kellet's pink-noise filter. State is local to this stream.
        pink[0] = 0.99886 * pink[0] + white * 0.0555179
        pink[1] = 0.99332 * pink[1] + white * 0.0750759
        pink[2] = 0.96900 * pink[2] + white * 0.1538520
        pink[3] = 0.86650 * pink[3] + white * 0.3104856
        pink[4] = 0.55000 * pink[4] + white * 0.5329522
        pink[5] = -0.7616 * pink[5] - white * 0.0168980
        val value = pink.sum() + white * 0.5362
        pink[6] = white * 0.115926
        return value * 0.1
    }

    fun next(): Double {
        if (finished) return 0.0
        val c = spec
        gain += (c.gain - gain) * ramp
        if (c.wave == Wave.SWEEP) {
            hz = c.sweep.frequency(frame, rate)
        } else {
            hz += (c.hz - hz) * glide
        }
        frame++
        if (hz == 0.0) return 0.0
        val step = hz / rate
        phase = cycle(phase + step)
        val t = cycle(phase + c.phase / 360)
        val raw = when (c.wave) {
            Wave.SINE, Wave.SWEEP -> sin(2 * PI * t)
            Wave.SQUARE -> {
                val duty = c.duty.coerceIn(step, 1 - step)
                val ideal = if (t < duty) 1.0 else -1.0
                ideal + blep(t, step) - blep(cycle(t - duty), step)
            }
            Wave.SAW -> (2 * t - 1 - blep(t, step)) * if (c.falling) -1 else 1
            Wave.TRIANGLE -> 1 - 4 * abs(t - 0.5) +
                4 * (blamp(t, step) - blamp(cycle(t + 0.5), step))
            Wave.WHITE, Wave.PINK -> noise()
        }
        val envelope = if (c.wave == Wave.SWEEP) {
            val index = (frame - 1) % c.sweep.period(rate)
            val left = c.sweep.path(rate) - index - 1
            val edge = min(rate * 0.004, c.sweep.path(rate) * 0.1)
            min(1.0, min(index, left) / edge)
        } else 1.0
        val value = raw.coerceIn(-1.0, 1.0) * gain * envelope
        return if (c.inverted) -value else value
    }
}

private class Voice(private val rate: Int, initial: Channel) {
    val current = Oscillator(rate).apply { reset(initial) }
    private val previous = Oscillator(rate)
    private val fadeFrames = rate / 200
    private var total = fadeFrames
    private var remaining = 0

    fun update(channel: Channel, smooth: Boolean, crossfade: Boolean, sync: Oscillator? = null) {
        if (crossfade) {
            previous.copyFrom(current)
            total = if (channel.wave == Wave.SWEEP) {
                min(fadeFrames.toLong(), channel.sweep.path(rate) / 10).toInt().coerceAtLeast(1)
            } else fadeFrames
            remaining = total
        }
        if (sync != null) current.copyFrom(sync)
        current.configure(channel, smooth)
    }

    fun next(): Float {
        val sample = current.next()
        if (remaining == 0) return sample.toFloat()
        val mix = (remaining--).toDouble() / total
        return (previous.next() * mix + sample * (1 - mix)).toFloat()
    }
}

/** Owned exclusively by a single render worker. No allocations in render(). */
class SignalRenderer(initial: RenderPlan) {
    private val left = Voice(initial.rate, initial.left)
    private val right = Voice(initial.rate, initial.independent().right)
    private var plan = initial
    private val gateRamp = (1.0 - exp(-1.0 / (initial.rate * 0.004))).toFloat()
    private var leftGate = if (initial.route == Route.RIGHT) 0f else 1f
    private var rightGate = if (initial.route == Route.LEFT) 0f else 1f

    init {
        left.current.reset(initial.independent().left)
    }

    fun update(next: RenderPlan, smooth: Boolean = false) {
        require(next.rate == plan.rate)
        val before = plan.independent()
        val after = next.independent()
        val relink = next.route != Route.INDEPENDENT && plan.route == Route.INDEPENDENT
        left.update(after.left, smooth, changed(before.left, after.left))
        right.update(after.right, smooth, changed(before.right, after.right) || relink,
            if (relink) left.current else null)
        plan = next
    }

    private fun changed(a: Channel, b: Channel) = a.wave != b.wave || a.phase != b.phase ||
        a.inverted != b.inverted || a.sweep != b.sweep || a.falling != b.falling ||
        a.seed != b.seed || a.duty != b.duty

    fun render(stereo: FloatArray, frames: Int = stereo.size / 2): Int {
        require(frames in 0..stereo.size / 2)
        val leftTarget = if (plan.route == Route.RIGHT) 0f else 1f
        val rightTarget = if (plan.route == Route.LEFT) 0f else 1f
        for (i in 0 until frames) {
            if (left.current.finished && right.current.finished) return i
            val l = left.next()
            val r = right.next()
            leftGate += (leftTarget - leftGate) * gateRamp
            rightGate += (rightTarget - rightGate) * gateRamp
            stereo[2 * i] = l * leftGate
            stereo[2 * i + 1] = r * rightGate
        }
        return frames
    }
}
