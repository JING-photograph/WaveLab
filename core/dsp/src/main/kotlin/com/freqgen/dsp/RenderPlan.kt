package com.freqgen.dsp

import kotlin.math.*

enum class Wave { SINE, WHITE, SQUARE, TRIANGLE, SAW, PINK, SWEEP }
enum class Route { LINKED, LEFT, RIGHT, INVERTED, PHASE, INDEPENDENT }
enum class Direction { FORWARD, REVERSE, RETURN }

data class Sweep(
    val start: Double = 20.0,
    val end: Double = 20000.0,
    val ms: Long = 10000,
    val logarithmic: Boolean = true,
    val direction: Direction = Direction.FORWARD,
    val repeats: Int = 1, // zero means continuous
    val gapMs: Long = 0
) {
    init {
        require(start in 1.0..20000.0 && end in 1.0..20000.0)
        require(ms in 1..3600000 && gapMs in 0..3600000 && repeats in 0..10000)
    }

    fun frames(rate: Int) = (ms * rate + 500) / 1000
    fun path(rate: Int) = frames(rate) * if (direction == Direction.RETURN) 2 else 1
    fun period(rate: Int) = path(rate) + (gapMs * rate + 500) / 1000
    fun length(rate: Int) = if (repeats == 0) Long.MAX_VALUE else
        period(rate) * (repeats - 1) + path(rate)

    fun frequency(frame: Long, rate: Int): Double {
        val index = frame % period(rate)
        if (index >= path(rate)) return 0.0
        val n = frames(rate)
        val u = (index % n).toDouble() / (n - 1)
        val fraction = if (direction == Direction.REVERSE || index >= n) 1 - u else u
        return if (logarithmic) start * (end / start).pow(fraction)
        else start + (end - start) * fraction
    }
}

data class Channel(
    val wave: Wave = Wave.SINE,
    val hz: Double = 1000.0,
    val db: Double = -24.0,
    val phase: Double = 0.0,
    val duty: Double = 0.5,
    val falling: Boolean = false,
    val muted: Boolean = false,
    val inverted: Boolean = false,
    val seed: Long = 1L,
    val sweep: Sweep = Sweep()
) {
    init {
        require(hz in 1.0..20000.0 && db in -90.0..0.0)
        require(phase in 0.0..360.0 && duty in 0.01..0.99)
    }
    fun minDuty(rate: Int) = max(1, ceil(hz * 100 / rate).toInt())
    fun safeDuty(rate: Int): Channel {
        if (wave != Wave.SQUARE) return this
        val min = minDuty(rate)
        return copy(duty = duty.coerceIn(min / 100.0, (100 - min) / 100.0))
    }

    val gain = if (muted) 0.0 else 10.0.pow(db / 20.0)
    val noise get() = wave == Wave.WHITE || wave == Wave.PINK
    fun length(rate: Int) = if (wave == Wave.SWEEP) sweep.length(rate) else Long.MAX_VALUE
}

data class RenderPlan(
    val left: Channel = Channel(),
    val right: Channel = Channel(seed = 3),
    val route: Route = Route.LINKED,
    val offset: Double = 90.0,
    val rate: Int = 48000,
    val linkedFromRight: Boolean? = null
) {
    init {
        require(rate == 48000 || rate == 44100)
        require(left == left.safeDuty(rate))
        if (route == Route.INDEPENDENT) require(right == right.safeDuty(rate))
        require(offset in 0.0..360.0)
        require(route != Route.PHASE || !left.noise)
    }

    // When linked, right stores the parked channel. The live pair is derived separately.
    fun switch(target: Route, useRight: Boolean = false): RenderPlan {
        if (route == target) return this
        if (target == Route.INDEPENDENT) {
            val baseRight = linkedFromRight
            val base = if (baseRight == null) independent() else RenderPlan(
                left = if (baseRight) right else left,
                right = if (baseRight) left else right,
                route = target, rate = rate, offset = offset
            )
            // The mute control was removed; a channel parked while in LEFT/RIGHT
            // (or restored from an old plan) must not leave a dead channel here.
            return base.copy(
                left = base.left.copy(muted = false),
                right = base.right.copy(muted = false),
            )
        }
        if (route != Route.INDEPENDENT) return copy(route = target)
        val source = if (useRight) right else left
        val other = if (useRight) left else right
        return copy(left = source, right = other, route = target, linkedFromRight = useRight)
    }

    fun independent(): RenderPlan {
        if (route == Route.INDEPENDENT) return this
        val second = when (route) {
            Route.LEFT -> left.copy(muted = true)
            Route.INVERTED -> left.copy(inverted = !left.inverted)
            Route.PHASE -> left.copy(phase = (left.phase + offset) % 360)
            else -> left
        }
        return copy(
            left = if (route == Route.RIGHT) left.copy(muted = true) else left,
            right = second, route = Route.INDEPENDENT
        )
    }
}
