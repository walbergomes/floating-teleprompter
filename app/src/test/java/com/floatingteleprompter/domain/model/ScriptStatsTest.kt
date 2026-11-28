package com.floatingteleprompter.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ScriptStatsTest {

    @Test
    fun wordCount_ignoresExtraWhitespaceAndLineBreaks() {
        assertEquals(5, ScriptStats.wordCount("  Fala,   pessoal!\n\nbem\tcom vocês?  "))
    }

    @Test
    fun wordCount_ofABlankText_isZero() {
        assertEquals(0, ScriptStats.wordCount("   \n "))
    }

    @Test
    fun estimatedSeconds_usesTheAverageSpeakingPace() {
        assertEquals(60, ScriptStats.estimatedSeconds(150))
        assertEquals(1, ScriptStats.estimatedSeconds(1)) // rounds up: never 0 for a non-empty text
        assertEquals(0, ScriptStats.estimatedSeconds(0))
    }
}
