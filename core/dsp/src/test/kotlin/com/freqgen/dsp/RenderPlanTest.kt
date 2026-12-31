package com.freqgen.dsp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RenderPlanTest {
    @Test fun enteringIndependentUnmutesBothChannels() {
        for (route in listOf(Route.LEFT, Route.RIGHT, Route.LINKED)) {
            val plan = RenderPlan(route = route).switch(Route.INDEPENDENT)
            assertFalse("$route left muted", plan.left.muted)
            assertFalse("$route right muted", plan.right.muted)
            val data = FloatArray(2 * 1024)
            SignalRenderer(plan).render(data)
            assertTrue("$route left silent", (0 until data.size step 2).any { abs(data[it]) > 1e-6f })
            assertTrue("$route right silent", (1 until data.size step 2).any { abs(data[it]) > 1e-6f })
        }
    }
}
