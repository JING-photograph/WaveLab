package com.freqgen.audio

import com.freqgen.dsp.AnalysisConfig
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CapturePipelineTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun fullQueueIsReported() {
        val pipeline = CapturePipeline(AnalysisConfig(48000), capacity = 1)
        val file = folder.root.resolve("a.wav")
        pipeline.record(file, shortArrayOf(1), 0, 1)
        assertThrows(IOException::class.java) { pipeline.record(file, shortArrayOf(2), 0, 1) }
    }

    @Test fun slowDisplayDoesNotBlockRecordingAndCancellationDrainsBothSegments() = runBlocking {
        val a = folder.root.resolve("a.wav")
        val b = folder.root.resolve("b.wav")
        val pipeline = CapturePipeline(AnalysisConfig(48000))
        val display = CompletableDeferred<Unit>()
        val queued = CompletableDeferred<Unit>()
        val job = launch {
            pipeline.run({
                display.complete(Unit)
                awaitCancellation()
            }) {
                val pcm = ShortArray(4096) { 42 }
                pipeline.analyze("test", pcm)
                display.await()
                repeat(20) {
                    pipeline.record(a, pcm, 0, 100)
                    pipeline.analyze("test", pcm)
                }
                pipeline.record(null, pcm, 0, 1)
                pipeline.record(b, pcm, 10, 50)
                pcm.fill(0)
                queued.complete(Unit)
                awaitCancellation()
            }
        }
        withTimeout(5000) { queued.await(); job.cancelAndJoin() }
        assertEquals(4044L, a.length())
        assertEquals(144L, b.length())
        assertEquals(42, b.readBytes()[44].toInt())
    }
}
