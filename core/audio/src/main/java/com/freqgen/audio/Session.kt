package com.freqgen.audio

enum class Stage { IDLE, STARTING, PLAYING, STOPPING, FAILED }

data class Session(
    val id: Long = 0,
    val stage: Stage = Stage.IDLE,
    val pending: Boolean = false,
    val locked: Boolean = false,
    val error: String? = null
) {
    val active get() = stage == Stage.STARTING || stage == Stage.PLAYING || pending

    fun start(): Session = when (stage) {
        Stage.IDLE, Stage.FAILED -> Session(id + 1, Stage.STARTING)
        Stage.STOPPING -> if (locked) this else copy(pending = true)
        else -> this
    }

    fun stop(expected: Long, reason: String? = null): Session {
        if (expected != id || stage == Stage.IDLE || stage == Stage.FAILED) return this
        return copy(stage = Stage.STOPPING, pending = false, locked = locked || reason != null,
            error = reason ?: error)
    }

    fun released(expected: Long, failure: String?): Session {
        if (id != expected) return this
        val problem = error ?: failure
        if (problem != null) return Session(id, Stage.FAILED, error = problem)
        return if (pending && !locked) Session(id + 1, Stage.STARTING) else Session(id)
    }
}
