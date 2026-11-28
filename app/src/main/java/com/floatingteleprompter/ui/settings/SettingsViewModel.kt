package com.floatingteleprompter.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.OverlayBoundsRepository
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.permissions.AppPermissions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: ReadingPreferences,
    val overlayGranted: Boolean = false,
    val notificationsEnabled: Boolean = false,
    /** True right after the window position was reset, until the confirmation has been shown. */
    val windowPositionReset: Boolean = false,
)

private data class PermissionStatus(val overlayGranted: Boolean, val notificationsEnabled: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readingPreferencesRepository: ReadingPreferencesRepository,
    private val appPermissions: AppPermissions,
    private val overlayBoundsRepository: OverlayBoundsRepository,
) : ViewModel() {

    // Values being dragged on a slider: shown (and previewed) right away, saved once the finger is lifted,
    // instead of writing the preferences file dozens of times per second.
    private val draft = MutableStateFlow<ReadingPreferences?>(null)
    private val permissions = MutableStateFlow(readPermissions())
    private val windowPositionReset = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState?> = combine(
        readingPreferencesRepository.readingPreferences,
        draft,
        permissions,
        windowPositionReset,
    ) { stored, draft, permissions, windowPositionReset ->
        SettingsUiState(
            preferences = draft ?: stored,
            overlayGranted = permissions.overlayGranted,
            notificationsEnabled = permissions.notificationsEnabled,
            windowPositionReset = windowPositionReset,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    /** Called every time the screen resumes, e.g. coming back from the system settings. */
    fun onResume() {
        permissions.value = readPermissions()
    }

    fun onFontSizeChange(fontSizeSp: Int) = edit { it.copy(fontSizeSp = fontSizeSp) }

    fun onScrollSpeedChange(dpPerSecond: Float) = edit { it.copy(scrollSpeedDpPerSecond = dpPerSecond) }

    fun onBackgroundOpacityChange(opacity: Float) = edit { it.copy(backgroundOpacity = opacity) }

    fun onCountdownChange(seconds: Int) = edit { it.copy(countdownSeconds = seconds) }

    /** Called when a slider is released. */
    fun onEditFinished() {
        val pending = draft.value ?: return
        viewModelScope.launch {
            readingPreferencesRepository.save(pending)
            // Dropped only after the write, so the slider never jumps back to the old value meanwhile; a newer
            // edit made during the write is kept.
            draft.compareAndSet(pending, null)
        }
    }

    fun onMirroredChange(mirrored: Boolean) {
        edit { it.copy(mirrored = mirrored) }
        onEditFinished()
    }

    fun onTextColorSelected(argb: Int) {
        edit { it.copy(textColorArgb = argb) }
        onEditFinished()
    }

    /** The floating window goes back to the strip below the camera (both orientations) next time it opens. */
    fun onResetWindowPosition() {
        viewModelScope.launch {
            overlayBoundsRepository.clearBounds()
            windowPositionReset.value = true
        }
    }

    fun onWindowPositionResetShown() {
        windowPositionReset.value = false
    }

    private fun readPermissions() = PermissionStatus(
        overlayGranted = appPermissions.canDrawOverlays(),
        notificationsEnabled = appPermissions.areNotificationsEnabled(),
    )

    private fun edit(transform: (ReadingPreferences) -> ReadingPreferences) {
        // Build on the pending draft first: uiState only catches up after the next dispatch, so consecutive
        // edits based on it would overwrite each other.
        val current = draft.value ?: uiState.value?.preferences ?: return
        draft.value = transform(current)
    }
}
