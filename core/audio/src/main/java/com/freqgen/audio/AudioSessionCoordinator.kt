package com.freqgen.audio

/** Main-thread arbitration. Capture may coexist with generation, never with preview. */
class AudioSessionCoordinator {
    private var capturing = false
    private var previewing = false
    val canGenerate get() = !previewing

    fun beginCapture(): Boolean {
        if (capturing || previewing) return false
        capturing = true
        return true
    }

    fun endCapture() { capturing = false }

    fun reservePreview(): Boolean {
        if (capturing || previewing) return false
        previewing = true
        return true
    }

    fun endPreview() { previewing = false }
}
