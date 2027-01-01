package com.freqgen.app

internal val WAVEFORM_WINDOW_OPTIONS = listOf(50, 100, 250, 500, 1000, 2000, 5000)
internal val WAVEFORM_WINDOW_RANGE = 50..5000

internal fun waveformWindowLabel(milliseconds: Int): String =
    if (milliseconds % 1000 == 0) "${milliseconds / 1000} s" else "$milliseconds ms"
