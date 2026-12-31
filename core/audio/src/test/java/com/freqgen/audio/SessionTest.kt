package com.freqgen.audio

import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test fun emergencyCancelsQueuedRestart() {
        val queued = Session().start().stop(1).start()
        assertTrue(queued.pending)
        val stopped = queued.stop(1, "unplugged").start().released(1, null)
        assertFalse(stopped.active)
        assertEquals(Stage.FAILED, stopped.stage)
        assertEquals(2L, stopped.start().id)
    }

    @Test fun repeatedStartStopAndLateCallbacks() {
        var state = Session().start()
        repeat(100) {
            val old = state.id
            state = state.stop(old).start().released(old, null)
            assertEquals(old + 1, state.id)
            assertEquals(state, state.stop(old))
            assertEquals(state, state.released(old, "stale"))
            assertEquals(state, state.start())
        }
    }

    @Test fun lastStopWinsAndFailuresNeverRestart() {
        val queued = Session().start().stop(1).start()
        assertEquals(Stage.IDLE, queued.stop(1).released(1, null).stage)
        assertEquals(Stage.FAILED, queued.released(1, "failed").stage)
    }
}
