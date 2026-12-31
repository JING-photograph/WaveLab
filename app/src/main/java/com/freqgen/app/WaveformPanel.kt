package com.freqgen.app

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.*
import androidx.compose.ui.unit.Dp
import com.freqgen.audio.AudioEngine
import com.freqgen.ui.GeneratorWaveform
import com.freqgen.dsp.RenderPlan
import com.freqgen.dsp.SignalRenderer
import com.freqgen.dsp.Wave
import kotlinx.coroutines.delay


@Composable
internal fun WaveformPanel(engine: AudioEngine, playing: Boolean, plan: RenderPlan, height: Dp) {
    val owner = LocalContext.current as LifecycleOwner
    val data = remember { FloatArray(1024) }
    val scratch = remember { FloatArray(1024) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing, owner) {
        data.fill(0f)
        if (!playing) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            engine.setScopeEnabled(true)
            try {
                while (true) {
                    if (engine.readScope(scratch)) {
                        scratch.copyInto(data)
                        tick++
                    }
                    delay(33)
                }
            } finally {
                engine.setScopeEnabled(false)
            }
        }
    }
    val preview = remember(if (playing) null else plan) {
        if (playing) null else {
            val channel = plan.left
            val sampleHz = if (channel.noise) 1000.0 else 187.5
            val previewWave = if (channel.wave == Wave.SWEEP) Wave.SINE else channel.wave
            val source = channel.copy(wave = previewWave, hz = sampleHz, muted = false, db = 0.0)
            val previewPlan = RenderPlan(left = source.safeDuty(48000))
            val renderer = SignalRenderer(previewPlan)
            val buffer = FloatArray(1024)
            repeat(3) { renderer.render(buffer) }
            buffer
        }
    }
    GeneratorWaveform(playing, preview ?: data, tick, height)
}
