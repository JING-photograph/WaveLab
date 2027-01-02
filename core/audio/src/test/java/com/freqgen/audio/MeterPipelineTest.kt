package com.freqgen.audio

import com.freqgen.dsp.AnalysisConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class MeterPipelineTest {
    @Test fun allNewSamplesCountEvenIfNoIntermediateFftFramesAreRequested() = runBlocking {
        for (window in listOf(50, 5000)) {
            val pipeline = CapturePipeline(AnalysisConfig(48000), waveformWindowMs = window)
            val next = CompletableDeferred<MicrophoneFrame>()
            val input = MeterInput(15, "mic", 9, 48000, 1)
            pipeline.run({ next.complete(it) }) {
                val pcm = ShortArray(1002) { 8192 }
                pcm[0] = Short.MAX_VALUE
                pcm[1001] = Short.MIN_VALUE
                repeat(480) { pipeline.appendInput(pcm, 1, 1000, 42) }
                pipeline.analyze("mic", ShortArray(4096), input)
                val frame = withTimeout(3000) { next.await() }
                assertEquals(input, frame.input)
                assertEquals(42L, frame.level.calibration!!.id)
                assertEquals(-12.0412, frame.level.calibration!!.measuredDbfs!!, 0.001)
                assertEquals(-12.0412, frame.level.slowDbfs!!, 0.001)
                assertFalse(frame.level.warmingUp)
            }
        }
    }
}
