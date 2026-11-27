package com.floatingteleprompter.overlay

import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.ScrollEngine
import com.floatingteleprompter.scroll.ScrollState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the teleprompter window is showing and how it scrolls, independent of the Android service that hosts
 * it. Not thread-safe: use it from the main thread, with a main-thread [scope].
 */
class TeleprompterSession(
    private val scriptRepository: ScriptRepository,
    private val readingPreferencesRepository: ReadingPreferencesRepository,
    scope: CoroutineScope,
) {

    private val engine = ScrollEngine(ReadingPreferences.DEFAULT_SCROLL_SPEED_DP_PER_SECOND)
    val scrollState: StateFlow<ScrollState> = engine.state

    private val _content = MutableStateFlow<OverlayUiState?>(null)

    /** The script and display preferences; null until a script is loaded. */
    val content: StateFlow<OverlayUiState?> = _content.asStateFlow()

    init {
        // Style and countdown follow the preferences live (e.g. edited in the app while the window is open).
        scope.launch {
            readingPreferencesRepository.readingPreferences.collect { preferences ->
                engine.setCountdownSeconds(preferences.countdownSeconds)
                _content.update { it?.copy(preferences = preferences) }
            }
        }
    }

    /** Shows [scriptId] from the top, waiting for play. Returns false if the script no longer exists. */
    suspend fun load(scriptId: Long): Boolean {
        val script = scriptRepository.getScript(scriptId) ?: return false
        val preferences = readingPreferencesRepository.readingPreferences.first()
        engine.setSpeed(preferences.scrollSpeedDpPerSecond)
        engine.setCountdownSeconds(preferences.countdownSeconds)
        engine.restart()
        _content.value = OverlayUiState(script.title, script.content, preferences)
        return true
    }

    fun togglePlayPause() = engine.togglePlayPause()

    fun restart() = engine.restart()

    fun onFrame(frameTimeNanos: Long) = engine.onFrame(frameTimeNanos)

    fun setMaxOffset(maxOffsetDp: Float) = engine.setMaxOffset(maxOffsetDp)
}
