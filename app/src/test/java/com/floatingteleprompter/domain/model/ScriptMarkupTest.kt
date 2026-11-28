package com.floatingteleprompter.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptMarkupTest {

    @Test
    fun pauses_withAndWithoutDuration() {
        val text = "Oi. [pausa] Tudo bem? [pausa 3s] Bora. [PAUSA 2 s] Fim. [pausa 5]"

        val markup = ScriptMarkup.parse(text)

        assertEquals(listOf(null, 3, 2, 5), markup.pauses.map { it.seconds })
        assertEquals("[pausa]", text.substring(markup.pauses[0].start, markup.pauses[0].end))
        assertTrue(markup.reminders.isEmpty())
    }

    @Test
    fun anyOtherBracketedText_isAReminder() {
        val text = "[olhe para a lente] Fala, pessoal! [sorria]"

        val markup = ScriptMarkup.parse(text)

        assertEquals(2, markup.reminders.size)
        assertEquals("[sorria]", text.substring(markup.reminders[1].start, markup.reminders[1].end))
    }

    @Test
    fun unclosedOrMultilineBrackets_areNormalText() {
        val markup = ScriptMarkup.parse("Texto [sem fim\ne outra] linha [")

        assertTrue(markup.pauses.isEmpty())
        assertTrue(markup.reminders.isEmpty())
    }

    @Test
    fun longPauses_areCappedAndZeroMeansWaitForATap() {
        val markup = ScriptMarkup.parse("[pausa 300s] [pausa 0s]")

        assertEquals(listOf(ScriptMarkup.MAX_PAUSE_SECONDS, null), markup.pauses.map { it.seconds })
    }

    @Test
    fun duration_countsOnlySpokenWords_plusTimedPauses() {
        val words = List(150) { "palavra" }.joinToString(" ")

        val markup = ScriptMarkup.parse("[respire fundo] $words [pausa 5s] [pausa]")

        assertEquals(150, markup.spokenWordCount)
        assertEquals(60 + 5, markup.estimatedSeconds)
    }
}
