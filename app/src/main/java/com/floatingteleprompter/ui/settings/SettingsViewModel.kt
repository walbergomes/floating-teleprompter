package com.floatingteleprompter.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.domain.model.ReadingPreferences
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
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readingPreferencesRepository: ReadingPreferencesRepository,
) : ViewModel() {

    // Values being dragged on a slider: shown (and previewed) right away, saved once the finger is lifted,
    // instead of writing the preferences file dozens of times per second.
    private val draft = MutableStateFlow<ReadingPreferences?>(null)

    val uiState: StateFlow<SettingsUiState?> = combine(
        readingPreferencesRepository.readingPreferences,
        draft,
    ) { stored, draft ->
        SettingsUiState(preferences = draft ?: stored)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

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

    fun onTextColorSelected(argb: Int) {
        edit { it.copy(textColorArgb = argb) }
        onEditFinished()
    }

    private fun edit(transform: (ReadingPreferences) -> ReadingPreferences) {
        // Build on the pending draft first: uiState only catches up after the next dispatch, so consecutive
        // edits based on it would overwrite each other.
        val current = draft.value ?: uiState.value?.preferences ?: return
        draft.value = transform(current)
    }
}
