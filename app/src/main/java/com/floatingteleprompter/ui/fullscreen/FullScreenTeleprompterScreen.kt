package com.floatingteleprompter.ui.fullscreen

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.floatingteleprompter.domain.model.FullScreenOrientation
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.teleprompter.ControlIconButton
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

    val content = viewModel.content.collectAsStateWithLifecycle().value
    content?.let { LockedOrientation(it.preferences.fullScreenOrientation) }

    FullScreenTeleprompterContent(
        state = content,
        scrollState = viewModel.scrollState.collectAsStateWithLifecycle(),
        onFrame = viewModel::onFrame,
        onMaxOffsetChange = viewModel::setMaxOffset,
        onPausePointsChange = viewModel::setPausePoints,
        onTogglePlayPause = viewModel::togglePlayPause,
        onPause = viewModel::pause,
        onRestart = viewModel::restart,
        onSpeedDown = viewModel::decreaseSpeed,
        onSpeedUp = viewModel::increaseSpeed,
        onFontSmaller = viewModel::decreaseFontSize,
        onFontLarger = viewModel::increaseFontSize,
        onOrientationChange = viewModel::setOrientation,
        onClose = onClose,
    )
}

/**
 * The script on a black screen, with the same reading line and controls as the floating window. The controls
 * float over the bottom of the text and fade out while reading; tapping the text pauses and resumes. "Aa" opens
 * the font size and orientation, adjusted here so their real effect can be judged from where the text is read.
 * The volume keys change the speed, so a Bluetooth selfie remote can adjust it from afar.
 */
@Composable
fun FullScreenTeleprompterContent(
    state: TeleprompterUiState?,
    scrollState: State<ScrollState>,
    onFrame: (frameTimeNanos: Long) -> Unit,
    onMaxOffsetChange: (maxOffsetDp: Float) -> Unit,
    onPausePointsChange: (List<PausePoint>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onFontSmaller: () -> Unit,
    onFontLarger: () -> Unit,
    onOrientationChange: (FullScreenOrientation) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = rememberPlaybackStatus(scrollState)
    ScrollFrames(needsFrames = status.needsFrames, onFrame = onFrame)
    val controls = rememberAutoHideControls(isRunning = status.isRunning)
    val togglePlayPause = controls.interaction(onTogglePlayPause)
    // Kept across the rotation that choosing an orientation may cause, to see the result and go on adjusting.
    var displayPanelOpen by rememberSaveable { mutableStateOf(false) }
    // The reading waits while adjusting, and starting it again puts the panel away.
    LaunchedEffect(status.isRunning) {
        if (status.isRunning) displayPanelOpen = false
    }
    // The screen itself holds the focus, so the volume keys reach it (taps on the controls don't take it away).
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Pure black: under a teleprompter glass only the text should reflect.
            .background(Color.Black)
            .onKeyEvent { event ->
                if (state == null) return@onKeyEvent false
                // The volume keys, on the phone or a Bluetooth selfie remote, change the speed (held: keeps
                // changing). Both press and release are consumed, so the media volume stays as it is.
                val changeSpeed = when (event.key) {
                    Key.VolumeUp -> onSpeedUp
                    Key.VolumeDown -> onSpeedDown
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    // The new speed shows in the controls; no vibration, which the camera's microphone could hear.
                    controls.reveal()
                    changeSpeed()
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (state == null) return@Box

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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .windowInsetsPadding(
                        WindowInsets.displayCutout
                            .union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    // Right above the progress bar.
                    .padding(top = 16.dp, bottom = 11.dp),
            ) {
                AnimatedVisibility(visible = displayPanelOpen) {
                    DisplayPanel(
                        fontSizeSp = state.preferences.fontSizeSp,
                        orientation = state.preferences.fullScreenOrientation,
                        onFontSmaller = controls.interaction(onFontSmaller),
                        onFontLarger = controls.interaction(onFontLarger),
                        onOrientationChange = { controls.interaction { onOrientationChange(it) }() },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
                PlaybackControls(
                    isRunning = status.isRunning,
                    speedDpPerSecond = status.speedDpPerSecond,
                    onRestart = controls.interaction(onRestart),
                    onSpeedDown = controls.interaction(onSpeedDown),
                    onSpeedUp = controls.interaction(onSpeedUp),
                    onTogglePlayPause = togglePlayPause,
                    onClose = onClose,
                ) {
                    ControlIconButton(
                        iconRes = R.drawable.ic_format_size,
                        contentDescription = stringResource(R.string.fullscreen_display_settings),
                        onClick = controls.interaction {
                            if (!displayPanelOpen) onPause()
                            displayPanelOpen = !displayPanelOpen
                        },
                    )
                }
            }
        }
    }
}

/** Font size −/+ and the orientation, over the controls. */
@Composable
private fun DisplayPanel(
    fontSizeSp: Int,
    orientation: FullScreenOrientation,
    onFontSmaller: () -> Unit,
    onFontLarger: () -> Unit,
    onOrientationChange: (FullScreenOrientation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontRange = ReadingPreferences.FULL_SCREEN_FONT_SIZE_SP_RANGE
    // A Surface, not just a background: it also gives the texts the theme's light color over this black screen.
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.settings_font_size),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = onFontSmaller, enabled = fontSizeSp > fontRange.first) {
                    Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.fullscreen_font_smaller))
                }
                Text(
                    text = stringResource(R.string.settings_font_size_value, fontSizeSp),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 72.dp),
                )
                FilledTonalIconButton(onClick = onFontLarger, enabled = fontSizeSp < fontRange.last) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.fullscreen_font_larger))
                }
            }
            Text(
                text = stringResource(R.string.fullscreen_orientation),
                style = MaterialTheme.typography.titleSmall,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = FullScreenOrientation.entries
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == orientation,
                        onClick = { onOrientationChange(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        // No check mark: the three labels must fit side by side in portrait.
                        icon = {},
                    ) {
                        Text(stringResource(option.labelRes), maxLines = 1)
                    }
                }
            }
        }
    }
}

@get:StringRes
private val FullScreenOrientation.labelRes: Int
    get() = when (this) {
        FullScreenOrientation.Auto -> R.string.fullscreen_orientation_auto
        FullScreenOrientation.Portrait -> R.string.fullscreen_orientation_portrait
        FullScreenOrientation.Landscape -> R.string.fullscreen_orientation_landscape
    }

/**
 * Applies the chosen orientation while this screen is shown, and goes back to following the phone when
 * leaving it. The lock survives the activity being recreated by the rotation it causes.
 *
 * Lint warns against locking the orientation; here it is the user's choice, for this screen only.
 */
@SuppressLint("SourceLockedOrientationActivity")
@Composable
private fun LockedOrientation(orientation: FullScreenOrientation) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, orientation) {
        activity.requestedOrientation = when (orientation) {
            FullScreenOrientation.Auto -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            FullScreenOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            FullScreenOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        onDispose {
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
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
            onPause = {},
            onRestart = {},
            onSpeedDown = {},
            onSpeedUp = {},
            onFontSmaller = {},
            onFontLarger = {},
            onOrientationChange = {},
            onClose = {},
        )
    }
}
