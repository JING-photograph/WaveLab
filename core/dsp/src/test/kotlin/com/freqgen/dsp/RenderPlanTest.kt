package com.freqgen.dsp

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RenderPlanTest {
    @Test fun enteringIndependentKeepsBothChannelsAudible() {
        for (route in listOf(Route.LEFT, Route.RIGHT, Route.LINKED)) {
            val plan = RenderPlan(route = route).switch(Route.INDEPENDENT)
            val data = FloatArray(2 * 2048)
            SignalRenderer(plan).render(data)
            assertTrue("$route left silent", (0 until data.size step 2).any { abs(data[it]) > 1e-6f })
            assertTrue("$route right silent", (1 until data.size step 2).any { abs(data[it]) > 1e-6f })
        }
    }

    @Test fun singleChannelRoutesGateTheOtherOutput() {
        for (route in listOf(Route.LEFT, Route.RIGHT)) {
            val data = FloatArray(2 * 4096)
            SignalRenderer(RenderPlan(route = route)).render(data)
            val left = (0 until data.size step 2)
            val right = (1 until data.size step 2)
            if (route == Route.LEFT) {
                assertTrue("left silent", left.any { abs(data[it]) > 1e-6f })
                assertTrue("right not silent", right.all { data[it] == 0f })
            } else {
                assertTrue("left not silent", left.all { data[it] == 0f })
                assertTrue("right silent", right.any { abs(data[it]) > 1e-6f })
            }
        }
    }
}
