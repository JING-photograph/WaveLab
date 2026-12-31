package com.freqgen.app

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.*
import androidx.compose.ui.unit.Dp
import com.freqgen.audio.AudioEngine
import com.freqgen.ui.GeneratorWaveform
import kotlinx.coroutines.delay


@Composable
internal fun WaveformPanel(engine: AudioEngine, playing: Boolean, height: Dp) {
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
    GeneratorWaveform(playing, data, tick, height)
}
