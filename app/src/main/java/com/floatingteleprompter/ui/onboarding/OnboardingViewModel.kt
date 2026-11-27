package com.floatingteleprompter.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.permissions.AppPermissions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class NotificationStatus {
    Enabled,

    /** Android 13+ and the system prompt can still be shown. */
    Requestable,

    /** Disabled in settings, or the system no longer shows the prompt: only the settings screen helps. */
    Blocked,
}

data class OnboardingUiState(
    val overlayGranted: Boolean,
    val notificationStatus: NotificationStatus,
) {
    /** Notifications are recommended but optional; only the overlay permission is required. */
    val canContinue: Boolean get() = overlayGranted
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val permissions: AppPermissions,
) : ViewModel() {

    // Set when the system stops showing the notification prompt (denied twice / "don't ask again").
    private var notificationPromptBlocked = false
    private var overlayRecheckJob: Job? = null

    private val _uiState = MutableStateFlow(readPermissions())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /** Called every time the screen resumes, e.g. when the user comes back from the system settings. */
    fun onResume() {
        refresh()
        // Android 8.0 can report the overlay permission a moment late right after it is granted.
        overlayRecheckJob?.cancel()
        if (!_uiState.value.overlayGranted) {
            overlayRecheckJob = viewModelScope.launch {
                delay(OVERLAY_RECHECK_DELAY_MILLIS)
                refresh()
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean, canAskAgain: Boolean) {
        notificationPromptBlocked = !granted && !canAskAgain
        refresh()
    }

    private fun refresh() {
        _uiState.value = readPermissions()
    }

    private fun readPermissions() = OnboardingUiState(
        overlayGranted = permissions.canDrawOverlays(),
        notificationStatus = when {
            permissions.areNotificationsEnabled() -> NotificationStatus.Enabled
            permissions.canRequestNotificationPermission && !notificationPromptBlocked ->
                NotificationStatus.Requestable
            else -> NotificationStatus.Blocked
        },
    )

    companion object {
        internal const val OVERLAY_RECHECK_DELAY_MILLIS = 1_000L
    }
}
