package com.floatingteleprompter.ui.settings

import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.testing.FakeAppPermissions
import com.floatingteleprompter.testing.FakeReadingPreferencesRepository
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val stored = ReadingPreferences(fontSizeSp = 28, backgroundOpacity = 0.7f)
    private val preferences = FakeReadingPreferencesRepository(stored)
    private val permissions = FakeAppPermissions(overlayGranted = true, notificationsEnabled = false)

    /** Creates the ViewModel with its state collected, like the screen does. */
    private fun TestScope.createViewModel() = SettingsViewModel(preferences, permissions).also { viewModel ->
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
    }

    private fun SettingsViewModel.shown() = uiState.value!!.preferences

    @Test
    fun showsTheStoredPreferences() = runTest {
        assertEquals(stored, createViewModel().shown())
    }

    @Test
    fun draggingASlider_updatesTheScreenRightAwayWithoutSaving() = runTest {
        val viewModel = createViewModel()

        viewModel.onFontSizeChange(40)
        viewModel.onBackgroundOpacityChange(0.3f)
        runCurrent()

        assertEquals(40, viewModel.shown().fontSizeSp)
        assertEquals(0.3f, viewModel.shown().backgroundOpacity)
        assertEquals(stored, preferences.readingPreferences.value)
    }

    @Test
    fun releasingTheSlider_savesAndKeepsShowingTheNewValue() = runTest {
        val viewModel = createViewModel()

        viewModel.onFontSizeChange(40)
        viewModel.onScrollSpeedChange(55f)
        viewModel.onCountdownChange(0)
        viewModel.onEditFinished()
        runCurrent()

        val expected = stored.copy(fontSizeSp = 40, scrollSpeedDpPerSecond = 55f, countdownSeconds = 0)
        assertEquals(expected, preferences.readingPreferences.value)
        assertEquals(expected, viewModel.shown())
    }

    @Test
    fun choosingATextColor_savesImmediately() = runTest {
        val viewModel = createViewModel()

        viewModel.onTextColorSelected(0xFFFFEB3B.toInt())
        runCurrent()

        assertEquals(0xFFFFEB3B.toInt(), preferences.readingPreferences.value.textColorArgb)
    }

    @Test
    fun showsThePermissionStatus_andRefreshesItOnResume() = runTest {
        val viewModel = createViewModel()
        assertTrue(viewModel.uiState.value!!.overlayGranted)
        assertFalse(viewModel.uiState.value!!.notificationsEnabled)

        // Changed in the system settings while the app was in the background.
        permissions.overlayGranted = false
        permissions.notificationsEnabled = true
        viewModel.onResume()
        runCurrent()

        assertFalse(viewModel.uiState.value!!.overlayGranted)
        assertTrue(viewModel.uiState.value!!.notificationsEnabled)
    }

    @Test
    fun releasingWithoutChanges_doesNotWrite() = runTest {
        val viewModel = createViewModel()

        viewModel.onEditFinished()
        runCurrent()

        assertEquals(stored, preferences.readingPreferences.value)
    }
}
