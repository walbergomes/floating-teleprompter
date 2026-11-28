package com.floatingteleprompter.ui.fullscreen

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.teleprompter.PlaybackControls
import com.floatingteleprompter.teleprompter.ReadingProgress
import com.floatingteleprompter.teleprompter.ScrollFrames
import com.floatingteleprompter.teleprompter.TeleprompterText
import com.floatingteleprompter.teleprompter.TeleprompterUiState
import com.floatingteleprompter.teleprompter.rememberAutoHideControls
import com.floatingteleprompter.teleprompter.rememberPlaybackStatus
import com.floatingteleprompter.ui.theme.TeleprompterTheme

@Composable
fun FullScreenTeleprompterScreen(
    scriptId: Long,
    onClose: () -> Unit,
) {
    val viewModel = hiltViewModel<FullScreenTeleprompterViewModel, FullScreenTeleprompterViewModel.Factory>(
        creationCallback = { factory -> factory.create(scriptId) },
    )
    val isFinished by viewModel.isFinished.collectAsStateWithLifecycle()
    LaunchedEffect(isFinished) {
        if (isFinished) onClose()
    }

    ImmersiveMode()
    // Leaving the app (home button, an incoming call) pauses the reading; rotating the phone doesn't.
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.pause()
    }

    FullScreenTeleprompterContent(
        state = viewModel.content.collectAsStateWithLifecycle().value,
        scrollState = viewModel.scrollState.collectAsStateWithLifecycle(),
        onFrame = viewModel::onFrame,
        onMaxOffsetChange = viewModel::setMaxOffset,
        onPausePointsChange = viewModel::setPausePoints,
        onTogglePlayPause = viewModel::togglePlayPause,
        onRestart = viewModel::restart,
        onSpeedDown = viewModel::decreaseSpeed,
        onSpeedUp = viewModel::increaseSpeed,
        onClose = onClose,
    )
}

/**
 * The script on a black screen, with the same reading line and controls as the floating window. The controls
 * float over the bottom of the text and fade out while reading; tapping the text pauses and resumes.
 */
@Composable
fun FullScreenTeleprompterContent(
    state: TeleprompterUiState?,
    scrollState: State<ScrollState>,
    onFrame: (frameTimeNanos: Long) -> Unit,
    onMaxOffsetChange: (maxOffsetDp: Float) -> Unit,
    onPausePointsChange: (List<PausePoint>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // Pure black: under a teleprompter glass only the text should reflect.
            .background(Color.Black),
    ) {
        if (state == null) return@Box
        val status = rememberPlaybackStatus(scrollState)
        ScrollFrames(needsFrames = status.needsFrames, onFrame = onFrame)
        val controls = rememberAutoHideControls(isRunning = status.isRunning)
        val togglePlayPause = controls.interaction(onTogglePlayPause)

        Column(
            modifier = Modifier
                .fillMaxSize()
                // Keeps the text clear of the camera hole (at the top in portrait, on a side in landscape).
                .windowInsetsPadding(WindowInsets.displayCutout),
        ) {
            TeleprompterText(
                state = state,
                scrollState = scrollState,
                status = status,
                onMaxOffsetChange = onMaxOffsetChange,
                onPausePointsChange = onPausePointsChange,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.overlay_tap_to_toggle),
                        onClick = togglePlayPause,
                    ),
            )
            ReadingProgress(progress = { scrollState.value.progress })
        }
        AnimatedVisibility(
            visible = controls.visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PlaybackControls(
                isRunning = status.isRunning,
                speedDpPerSecond = status.speedDpPerSecond,
                onRestart = controls.interaction(onRestart),
                onSpeedDown = controls.interaction(onSpeedDown),
                onSpeedUp = controls.interaction(onSpeedUp),
                onTogglePlayPause = togglePlayPause,
                onClose = onClose,
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .windowInsetsPadding(
                        WindowInsets.displayCutout
                            .union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    // Right above the progress bar.
                    .padding(top = 16.dp, bottom = 11.dp),
            )
        }
    }
}

/**
 * Hides the status and navigation bars while this screen is shown (a swipe from the edge brings them back for
 * a moment) and keeps the screen from turning off.
 */
@Composable
private fun ImmersiveMode() {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(activity, view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
    }
}

@Preview(widthDp = 400, heightDp = 800)
@Composable
private fun FullScreenTeleprompterPreview() {
    TeleprompterTheme(dynamicColor = false) {
        FullScreenTeleprompterContent(
            state = TeleprompterUiState(
                scriptTitle = "Abertura",
                scriptContent = "Fala, pessoal! [sorria] Hoje eu vou mostrar como gravar lendo o roteiro com o " +
                    "celular preso embaixo do vidro do teleprompter.",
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
        )
    }
}
