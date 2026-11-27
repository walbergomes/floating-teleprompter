package com.floatingteleprompter.ui.onboarding

import com.floatingteleprompter.testing.FakeAppPermissions
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val permissions = FakeAppPermissions()

    private fun createViewModel() = OnboardingViewModel(permissions)

    // Overlay (required)

    @Test
    fun cannotContinue_withoutOverlayPermission() {
        val state = createViewModel().uiState.value

        assertFalse(state.overlayGranted)
        assertFalse(state.canContinue)
    }

    @Test
    fun onResume_picksUpOverlayPermissionGrantedInSettings() {
        val viewModel = createViewModel()

        permissions.overlayGranted = true
        viewModel.onResume()

        assertTrue(viewModel.uiState.value.overlayGranted)
        assertTrue(viewModel.uiState.value.canContinue)
    }

    @Test
    fun onResume_rechecksOverlayOnceMore_whenTheSystemReportsItLate() = runTest {
        val viewModel = createViewModel()

        viewModel.onResume() // still reported as denied (Android 8.0 delay)
        permissions.overlayGranted = true
        advanceTimeBy(OnboardingViewModel.OVERLAY_RECHECK_DELAY_MILLIS - 1)
        assertFalse(viewModel.uiState.value.overlayGranted)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.overlayGranted)
    }

    @Test
    fun notificationsAreOptional_forContinuing() {
        permissions.overlayGranted = true
        permissions.notificationsEnabled = false

        assertTrue(createViewModel().uiState.value.canContinue)
    }

    // Notifications (recommended)

    @Test
    fun notifications_enabled() {
        permissions.notificationsEnabled = true

        assertEquals(NotificationStatus.Enabled, createViewModel().uiState.value.notificationStatus)
    }

    @Test
    fun notifications_requestableOnAndroid13Plus_untilDeniedForGood() {
        val viewModel = createViewModel()
        assertEquals(NotificationStatus.Requestable, viewModel.uiState.value.notificationStatus)

        viewModel.onNotificationPermissionResult(granted = false, canAskAgain = true)
        assertEquals(NotificationStatus.Requestable, viewModel.uiState.value.notificationStatus)

        viewModel.onNotificationPermissionResult(granted = false, canAskAgain = false)
        assertEquals(NotificationStatus.Blocked, viewModel.uiState.value.notificationStatus)
    }

    @Test
    fun notifications_blockedThenEnabledInSettings_isPickedUpOnResume() {
        val viewModel = createViewModel()
        viewModel.onNotificationPermissionResult(granted = false, canAskAgain = false)

        permissions.notificationsEnabled = true
        viewModel.onResume()

        assertEquals(NotificationStatus.Enabled, viewModel.uiState.value.notificationStatus)
    }

    @Test
    fun notifications_grantedFromThePrompt() {
        val viewModel = createViewModel()

        permissions.notificationsEnabled = true
        viewModel.onNotificationPermissionResult(granted = true, canAskAgain = false)

        assertEquals(NotificationStatus.Enabled, viewModel.uiState.value.notificationStatus)
    }

    @Test
    fun notifications_disabledBeforeAndroid13_canOnlyBeFixedInSettings() {
        permissions.canRequestNotificationPermission = false
        permissions.notificationsEnabled = false

        assertEquals(NotificationStatus.Blocked, createViewModel().uiState.value.notificationStatus)
    }
}
