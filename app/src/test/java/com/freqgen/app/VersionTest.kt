package com.freqgen.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun newerMinorVersionWins() {
        assertTrue(compareVersions("v0.2.0", "0.1.0") > 0)
    }

    @Test
    fun comparesMissingComponentsAsZero() {
        assertEquals(0, compareVersions("0.2", "0.2.0"))
        assertTrue(compareVersions("0.2.1", "0.2") > 0)
    }

    @Test
    fun equalVersionsMatch() {
        assertEquals(0, compareVersions("v0.1.0", "0.1.0"))
    }

    @Test
    fun olderVersionLoses() {
        assertTrue(compareVersions("0.1.0", "0.2.0") < 0)
    }
}
