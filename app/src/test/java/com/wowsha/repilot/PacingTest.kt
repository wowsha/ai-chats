package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacingTest {
    @Test
    fun offShowsEverything() {
        assertEquals(500.0, pacedStep(0.0, 500, 0, 33), 0.0)
        assertEquals(0, readingCharsPerSecond("off"))
    }

    @Test
    fun revealsAtRoughlyTheSetSpeed() {
        var shown = 0.0
        repeat(30) { shown = pacedStep(shown, 10_000, 45, 33) } // about one second
        assertTrue("shown=$shown", shown in 40.0..70.0)
    }

    @Test
    fun neverShowsMoreThanExists() {
        assertEquals(10.0, pacedStep(9.9, 10, 90, 1000), 0.0)
        assertEquals(10.0, pacedStep(10.0, 10, 90, 1000), 0.0)
    }

    @Test
    fun bigBacklogSpeedsUp() {
        val small = pacedStep(0.0, 100, 45, 1000)
        val big = pacedStep(0.0, 8000, 45, 1000)
        assertTrue(big > small)
    }

    @Test
    fun cutsLandOnWordBoundaries() {
        val text = "hello wonderful world"
        assertEquals(6, snapToWord(text, 9))
        assertEquals(text.length, snapToWord(text, 99))
        assertEquals(0, snapToWord(text, 0))
        assertEquals(5, snapToWord(text, 5))
    }

    @Test
    fun unknownSpeedFallsBackToDefault() {
        assertEquals(45, readingCharsPerSecond("whatever"))
    }
}
