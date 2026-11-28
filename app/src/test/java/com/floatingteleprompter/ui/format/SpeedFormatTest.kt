package com.floatingteleprompter.ui.format

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedFormatTest {

    private val ptBr = Locale.forLanguageTag("pt-BR")

    @Test
    fun defaultSpeed_isOneTimes() {
        assertEquals("1,0", speedMultiplier(30f, ptBr))
    }

    @Test
    fun eachStepIsATenth() {
        assertEquals("1,1", speedMultiplier(33f, ptBr))
        assertEquals("0,9", speedMultiplier(27f, ptBr))
    }

    @Test
    fun speedsFromTheOldFiveStepScale_areRounded() {
        assertEquals("1,2", speedMultiplier(35f, ptBr))
    }

    @Test
    fun usesTheLocaleDecimalSeparator() {
        assertEquals("1.5", speedMultiplier(45f, Locale.US))
    }
}
