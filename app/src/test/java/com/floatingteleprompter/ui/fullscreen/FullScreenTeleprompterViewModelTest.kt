package com.floatingteleprompter.ui.fullscreen

import com.floatingteleprompter.domain.model.FullScreenOrientation
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.testing.FakeReadingPreferencesRepository
import com.floatingteleprompter.testing.FakeScriptRepository
import com.floatingteleprompter.testing.FakeTeleprompterLauncher
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FullScreenTeleprompterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val scripts = FakeScriptRepository(
        listOf(Script(id = 1, title = "Intro", content = "Olá, pessoal!", createdAt = 0, updatedAt = 0)),
    )
    private val preferences = FakeReadingPreferencesRepository(
        ReadingPreferences(scrollSpeedDpPerSecond = 30f, countdownSeconds = 0, fullScreenScrollSpeedDpPerSecond = 50f),
    )
    private val launcher = FakeTeleprompterLauncher()

    private fun createViewModel(scriptId: Long) =
        FullScreenTeleprompterViewModel(scriptId, scripts, preferences, launcher)

    @Test
    fun opens_withTheScriptAtTheTop_waitingForPlay() = runTest {
        val viewModel = createViewModel(scriptId = 1)
        assertNull(viewModel.content.value)

        advanceUntilIdle()

        assertEquals("Olá, pessoal!", viewModel.content.value?.scriptContent)
        assertEquals(ScrollPhase.Ready, viewModel.scrollState.value.phase)
        assertFalse(viewModel.isFinished.value)
    }

    @Test
    fun opening_closesTheFloatingWindow() {
        createViewModel(scriptId = 1)

        assertEquals(1, launcher.stopCount)
        assertTrue(launcher.startedScriptIds.isEmpty())
    }

    @Test
    fun unknownScript_finishes() = runTest {
        val viewModel = createViewModel(scriptId = 404)

        advanceUntilIdle()

        assertTrue(viewModel.isFinished.value)
    }

    @Test
    fun playPauseAndRestart_driveTheReading() = runTest {
        val viewModel = createViewModel(scriptId = 1)
        advanceUntilIdle()
        viewModel.setMaxOffset(1_000f)

        viewModel.togglePlayPause()
        viewModel.onFrame(0L)
        viewModel.onFrame(100_000_000L) // 100 ms at 50 dp/s
        assertEquals(ScrollPhase.Playing, viewModel.scrollState.value.phase)
        assertEquals(5f, viewModel.scrollState.value.offsetDp, 0.001f)

        viewModel.pause()
        assertEquals(ScrollPhase.Paused, viewModel.scrollState.value.phase)

        viewModel.restart()
        assertEquals(ScrollPhase.Ready, viewModel.scrollState.value.phase)
        assertEquals(0f, viewModel.scrollState.value.offsetDp)
    }

    @Test
    fun speedButtons_areRememberedAsTheFullScreenSpeed() = runTest {
        val viewModel = createViewModel(scriptId = 1)
        advanceUntilIdle()

        viewModel.increaseSpeed()
        advanceUntilIdle()

        assertEquals(53f, viewModel.scrollState.value.speedDpPerSecond)
        assertEquals(53f, preferences.readingPreferences.value.fullScreenScrollSpeedDpPerSecond)
        assertEquals(30f, preferences.readingPreferences.value.scrollSpeedDpPerSecond)
    }

    @Test
    fun fontSizeButtons_changeTheFullScreenSizeOnly() = runTest {
        val viewModel = createViewModel(scriptId = 1)
        advanceUntilIdle()
        val default = ReadingPreferences.DEFAULT_FULL_SCREEN_FONT_SIZE_SP
        val step = ReadingPreferences.FULL_SCREEN_FONT_SIZE_STEP_SP

        viewModel.increaseFontSize()
        viewModel.increaseFontSize()
        viewModel.decreaseFontSize()
        advanceUntilIdle()

        assertEquals(default + step, viewModel.content.value?.preferences?.fontSizeSp)
        assertEquals(default + step, preferences.readingPreferences.value.fullScreenFontSizeSp)
        assertEquals(ReadingPreferences.DEFAULT_FONT_SIZE_SP, preferences.readingPreferences.value.fontSizeSp)
    }

    @Test
    fun orientation_isRemembered() = runTest {
        val viewModel = createViewModel(scriptId = 1)
        advanceUntilIdle()

        viewModel.setOrientation(FullScreenOrientation.Landscape)
        advanceUntilIdle()

        assertEquals(FullScreenOrientation.Landscape, viewModel.content.value?.preferences?.fullScreenOrientation)
        assertEquals(FullScreenOrientation.Landscape, preferences.readingPreferences.value.fullScreenOrientation)
    }
}
