package com.freqgen.audio

import org.junit.Assert.*
import org.junit.Test

class AudioSessionCoordinatorTest {
    @Test fun generationCanAccompanyCaptureButPreviewIsExclusive() {
        val sessions = AudioSessionCoordinator()
        assertTrue(sessions.beginCapture())
        assertTrue(sessions.canGenerate)
        assertFalse(sessions.reservePreview())
        assertFalse(sessions.beginCapture())
        sessions.endCapture()
        assertTrue(sessions.reservePreview())
        assertFalse(sessions.canGenerate)
        assertFalse(sessions.beginCapture())
        assertFalse(sessions.reservePreview())
        sessions.endPreview()
        assertTrue(sessions.canGenerate)
        assertTrue(sessions.beginCapture())
    }
}
