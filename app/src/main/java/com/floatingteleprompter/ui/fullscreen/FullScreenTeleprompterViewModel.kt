package com.floatingteleprompter.ui.fullscreen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.TeleprompterMode
import com.floatingteleprompter.overlay.TeleprompterLauncher
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.teleprompter.TeleprompterSession
import com.floatingteleprompter.teleprompter.TeleprompterUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The teleprompter on the whole screen, for a phone used only to read while another camera records. Hosts the
 * same [TeleprompterSession] as the floating window, so the reading survives rotation.
 */
@HiltViewModel(assistedFactory = FullScreenTeleprompterViewModel.Factory::class)
class FullScreenTeleprompterViewModel @AssistedInject constructor(
    @Assisted scriptId: Long,
    scriptRepository: ScriptRepository,
    readingPreferencesRepository: ReadingPreferencesRepository,
    teleprompterLauncher: TeleprompterLauncher,
) : ViewModel() {

    private val session = TeleprompterSession(
        scriptRepository,
        readingPreferencesRepository,
        viewModelScope,
        TeleprompterMode.FullScreen,
    )

    /** The script and display preferences; null while loading. */
    val content: StateFlow<TeleprompterUiState?> = session.content
    val scrollState: StateFlow<ScrollState> = session.scrollState

    private val _isFinished = MutableStateFlow(false)

    /** Set when the screen should close: the script no longer exists. */
    val isFinished: StateFlow<Boolean> = _isFinished.asStateFlow()

    init {
        // One teleprompter at a time: an open floating window would sit on top of this screen.
        teleprompterLauncher.stop()
        viewModelScope.launch {
            if (!session.load(scriptId)) _isFinished.value = true
        }
    }

    fun onFrame(frameTimeNanos: Long) = session.onFrame(frameTimeNanos)

    fun setMaxOffset(maxOffsetDp: Float) = session.setMaxOffset(maxOffsetDp)

    fun setPausePoints(points: List<PausePoint>) = session.setPausePoints(points)

    fun togglePlayPause() = session.togglePlayPause()

    fun pause() = session.pause()

    fun restart() = session.restart()

    fun increaseSpeed() = session.increaseSpeed()

    fun decreaseSpeed() = session.decreaseSpeed()

    @AssistedFactory
    interface Factory {
        fun create(scriptId: Long): FullScreenTeleprompterViewModel
    }
}
