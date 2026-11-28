package com.floatingteleprompter.overlay

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.teleprompter.ControlIconButton
import com.floatingteleprompter.teleprompter.PLAYBACK_CONTROLS_HEIGHT
import com.floatingteleprompter.teleprompter.PlaybackControls
import com.floatingteleprompter.teleprompter.ReadingProgress
import com.floatingteleprompter.teleprompter.ScrollFrames
import com.floatingteleprompter.teleprompter.TeleprompterText
import com.floatingteleprompter.teleprompter.TeleprompterUiState
import com.floatingteleprompter.teleprompter.rememberAutoHideControls
import com.floatingteleprompter.teleprompter.rememberPlaybackStatus
import com.floatingteleprompter.teleprompter.teleprompterBackground

@Composable
fun OverlayContent(
    state: TeleprompterUiState,
    scrollState: State<ScrollState>,
    onFrame: (frameTimeNanos: Long) -> Unit,
    onMaxOffsetChange: (maxOffsetDp: Float) -> Unit,
    onPausePointsChange: (List<PausePoint>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onClose: () -> Unit,
    windowActions: OverlayWindowActions,
    modifier: Modifier = Modifier,
) {
    var adjusting by remember { mutableStateOf(false) }
    val status = rememberPlaybackStatus(scrollState)
    ScrollFrames(needsFrames = status.needsFrames, onFrame = onFrame)
    val controls = rememberAutoHideControls(isRunning = status.isRunning)
    val togglePlayPause = controls.interaction(onTogglePlayPause)
    val tapToToggleLabel = stringResource(R.string.overlay_tap_to_toggle)

    // Adjust mode: the text stays visible, the controls give way to the move/resize handles, and "Restaurar" /
    // "Pronto" sit over the text. The position is also saved every time a handle is released.
    val finishAdjusting = {
        adjusting = false
        windowActions.onSave()
    }
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                color = state.preferences.teleprompterBackground(),
                shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            )
            .then(if (adjusting) Modifier.adjustModeOutline(accent) else Modifier),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // The whole text is a big pause/resume target, easy to hit while recording.
                .clickable(
                    // While adjusting, a stray tap on the text must not start the reading.
                    enabled = !adjusting,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = tapToToggleLabel,
                    onClick = togglePlayPause,
                ),
        ) {
            // Only the reading content is mirrored; the controls are tapped directly on the phone.
            TeleprompterText(
                state = state,
                scrollState = scrollState,
                status = status,
                onMaxOffsetChange = onMaxOffsetChange,
                onPausePointsChange = onPausePointsChange,
                modifier = Modifier.fillMaxSize(),
            )
            if (adjusting) {
                AdjustActions(
                    onRestore = windowActions.onRestore,
                    onDone = finishAdjusting,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        ReadingProgress(progress = { scrollState.value.progress })
        // Hidden controls keep their space (the reading line must not move); tapping it also pauses.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PLAYBACK_CONTROLS_HEIGHT)
                .clickable(
                    enabled = !controls.visible && !adjusting,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = tapToToggleLabel,
                    onClick = togglePlayPause,
                ),
        ) {
            if (adjusting) {
                AdjustHandles(actions = windowActions)
                return@Box
            }
            // Qualified: the plain (non-ColumnScope) overload, since this Box sits inside a Column.
            androidx.compose.animation.AnimatedVisibility(visible = controls.visible, enter = fadeIn(), exit = fadeOut()) {
                PlaybackControls(
                    isRunning = status.isRunning,
                    speedDpPerSecond = status.speedDpPerSecond,
                    onRestart = controls.interaction(onRestart),
                    onSpeedDown = controls.interaction(onSpeedDown),
                    onSpeedUp = controls.interaction(onSpeedUp),
                    onTogglePlayPause = togglePlayPause,
                    onClose = onClose,
                ) {
                    // Moving/resizing lives in a separate mode: no drag handle near the screen edges, where
                    // Android's back gesture would take the drag and leave the camera app.
                    ControlIconButton(
                        iconRes = R.drawable.ic_open_in_full,
                        contentDescription = stringResource(R.string.overlay_adjust),
                        onClick = controls.interaction {
                            windowActions.onAdjustStart()
                            adjusting = true
                        },
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 400, heightDp = 200)
@Composable
private fun OverlayContentPreview() {
    OverlayContent(
        state = TeleprompterUiState(
            scriptTitle = "Abertura",
            scriptContent = "Fala, pessoal! Hoje eu vou mostrar como gravar lendo o roteiro sem tirar os olhos da câmera.",
            preferences = ReadingPreferences(),
        ),
        scrollState = remember { mutableStateOf(ScrollState(ScrollPhase.Ready, 0f, 30f)) },
        onFrame = {},
        onMaxOffsetChange = {},
        onPausePointsChange = {},
        onTogglePlayPause = {},
        onRestart = {},
        onSpeedDown = {},
        onSpeedUp = {},
        onClose = {},
        windowActions = OverlayWindowActions({}, { _, _ -> }, { _, _ -> }, {}, {}),
    )
}
