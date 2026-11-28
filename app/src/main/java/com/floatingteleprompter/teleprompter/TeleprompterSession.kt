package com.floatingteleprompter.teleprompter

import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.domain.model.ScriptMarkup
import com.floatingteleprompter.domain.model.TeleprompterMode
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollEngine
import com.floatingteleprompter.scroll.ScrollState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The script being read and how it looks. */
data class TeleprompterUiState(
    val scriptTitle: String,
    val scriptContent: String,
    /** Already adjusted to the session's mode (see [ReadingPreferences.forMode]). */
    val preferences: ReadingPreferences,
    /** Pauses and reminders of [scriptContent], parsed once per script. */
    val markup: ScriptMarkup = ScriptMarkup.parse(scriptContent),
)

/**
 * What the teleprompter is showing and how it scrolls, independent of what hosts it: the floating window's
 * service or the full-screen screen. Not thread-safe: use it from the main thread, with a main-thread [scope].
 *
 * Each [mode] reads and remembers its own font size and speed.
 */
class TeleprompterSession(
    private val scriptRepository: ScriptRepository,
    private val readingPreferencesRepository: ReadingPreferencesRepository,
    private val scope: CoroutineScope,
    private val mode: TeleprompterMode,
) {

    private val engine = ScrollEngine(ReadingPreferences.DEFAULT_SCROLL_SPEED_DP_PER_SECOND)
    val scrollState: StateFlow<ScrollState> = engine.state

    private val _content = MutableStateFlow<TeleprompterUiState?>(null)

    /** The script and display preferences; null until a script is loaded. */
    val content: StateFlow<TeleprompterUiState?> = _content.asStateFlow()

    init {
        // Style and countdown follow the preferences live (e.g. edited in the app while the window is open).
        scope.launch {
            readingPreferencesRepository.readingPreferences.collect { preferences ->
                engine.setCountdownSeconds(preferences.countdownSeconds)
                _content.update { it?.copy(preferences = preferences.forMode(mode)) }
            }
        }
    }

    /**
     * Shows [scriptId] from the top, waiting for play. Returns false if the script no longer exists.
     *
     * The stored speed is read only here: during the session the engine owns the speed, so the round trip of
     * our own writes through the preferences can't undo quick taps on the speed buttons.
     */
    suspend fun load(scriptId: Long): Boolean {
        val script = scriptRepository.getScript(scriptId) ?: return false
        val preferences = readingPreferencesRepository.readingPreferences.first().forMode(mode)
        engine.setSpeed(preferences.scrollSpeedDpPerSecond)
        engine.setCountdownSeconds(preferences.countdownSeconds)
        engine.restart()
        _content.value = TeleprompterUiState(script.title, script.content, preferences)
        return true
    }

    fun togglePlayPause() = engine.togglePlayPause()

    fun pause() = engine.pause()

    fun restart() = engine.restart()

    fun onFrame(frameTimeNanos: Long) = engine.onFrame(frameTimeNanos)

    fun setMaxOffset(maxOffsetDp: Float) = engine.setMaxOffset(maxOffsetDp)

    fun setPausePoints(points: List<PausePoint>) = engine.setPausePoints(points)

    /** Speed changes apply immediately and are remembered for the next session. */
    fun increaseSpeed() {
        engine.increaseSpeed()
        saveSpeed()
    }

    fun decreaseSpeed() {
        engine.decreaseSpeed()
        saveSpeed()
    }

    private fun saveSpeed() {
        val speed = engine.state.value.speedDpPerSecond
        scope.launch {
            when (mode) {
                TeleprompterMode.FloatingWindow -> readingPreferencesRepository.setScrollSpeed(speed)
                TeleprompterMode.FullScreen -> readingPreferencesRepository.setFullScreenScrollSpeed(speed)
            }
        }
    }
}
