package com.floatingteleprompter.teleprompter

import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.testing.FakeReadingPreferencesRepository
import com.floatingteleprompter.testing.FakeScriptRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeleprompterSessionTest {

    private val scripts = FakeScriptRepository(
        listOf(
            Script(id = 1, title = "Intro", content = "Olá, pessoal!", createdAt = 0, updatedAt = 0),
            Script(id = 2, title = "Outro", content = "Até a próxima!", createdAt = 0, updatedAt = 0),
        ),
    )
    private val preferences = FakeReadingPreferencesRepository(
        ReadingPreferences(scrollSpeedDpPerSecond = 50f, countdownSeconds = 0),
    )

    private fun TestScope.createSession() =
        TeleprompterSession(scripts, preferences, scope = backgroundScope).also { runCurrent() }

    @Test
    fun nothingIsShownBeforeLoading() = runTest {
        assertNull(createSession().content.value)
    }

    @Test
    fun load_showsTheScriptWithThePreferences_andWaitsAtTheTop() = runTest {
        val session = createSession()

        assertTrue(session.load(1))

        val content = session.content.value!!
        assertEquals("Intro", content.scriptTitle)
        assertEquals("Olá, pessoal!", content.scriptContent)
        assertEquals(preferences.readingPreferences.value, content.preferences)
        assertEquals(ScrollPhase.Ready, session.scrollState.value.phase)
    }

    @Test
    fun load_unknownScript_returnsFalse() = runTest {
        val session = createSession()

        assertFalse(session.load(404))
        assertNull(session.content.value)
    }

    @Test
    fun load_usesTheStoredSpeedAndCountdown() = runTest {
        val session = createSession()
        session.load(1)

        session.togglePlayPause()

        assertEquals(50f, session.scrollState.value.speedDpPerSecond)
        assertEquals(ScrollPhase.Playing, session.scrollState.value.phase) // countdown 0: no countdown
    }

    @Test
    fun loadingAnotherScript_startsItFromTheTop() = runTest {
        val session = createSession()
        session.load(1)
        session.setMaxOffset(1_000f)
        session.togglePlayPause()
        session.onFrame(0L)
        session.onFrame(1_000_000L)

        session.load(2)

        assertEquals("Outro", session.content.value?.scriptTitle)
        assertEquals(ScrollPhase.Ready, session.scrollState.value.phase)
        assertEquals(0f, session.scrollState.value.offsetDp)
    }

    @Test
    fun speedButtons_changeTheSpeedImmediatelyAndRememberIt() = runTest {
        val session = createSession()
        session.load(1)

        session.increaseSpeed()
        runCurrent()
        assertEquals(53f, session.scrollState.value.speedDpPerSecond)
        assertEquals(53f, preferences.readingPreferences.value.scrollSpeedDpPerSecond)

        session.decreaseSpeed()
        session.decreaseSpeed()
        runCurrent()
        assertEquals(47f, session.scrollState.value.speedDpPerSecond)
        assertEquals(47f, preferences.readingPreferences.value.scrollSpeedDpPerSecond)
    }

    @Test
    fun quickTaps_areNotUndoneByThePreferencesRoundTrip() = runTest {
        val session = createSession()
        session.load(1)

        // Taps arrive before the previous writes have been echoed back by the preferences flow.
        repeat(3) { session.increaseSpeed() }
        runCurrent()

        assertEquals(59f, session.scrollState.value.speedDpPerSecond)
        assertEquals(59f, preferences.readingPreferences.value.scrollSpeedDpPerSecond)
    }

    @Test
    fun preferenceChanges_updateTheStyleAndCountdownLive() = runTest {
        val session = createSession()
        session.load(1)

        preferences.setFontSizeSp(40)
        preferences.setCountdownSeconds(3)
        runCurrent()

        assertEquals(40, session.content.value?.preferences?.fontSizeSp)
        session.togglePlayPause()
        assertEquals(ScrollPhase.CountingDown, session.scrollState.value.phase)
    }
}
