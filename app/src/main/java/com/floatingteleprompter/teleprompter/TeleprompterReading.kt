package com.floatingteleprompter.teleprompter

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.domain.model.ScriptMarkup
import com.floatingteleprompter.scroll.PausePoint
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.ui.format.speedMultiplier
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/*
 * The reading experience shared by the floating window and the full screen: the script scrolling past the
 * reading line, the countdown, the progress bar and the playback controls.
 */

/** Scroll values that change rarely; reading them doesn't recompose on every scrolled frame. */
@Stable
class PlaybackStatus internal constructor(scrollState: State<ScrollState>) {
    val needsFrames by derivedStateOf { scrollState.value.needsFrames }
    val countdownSecondsLeft by derivedStateOf { scrollState.value.countdownSecondsLeft }
    val speedDpPerSecond by derivedStateOf { scrollState.value.speedDpPerSecond }
    val holdSecondsLeft by derivedStateOf { scrollState.value.holdSecondsLeft }

    /** Moving (or about to): the play button shows "pause". */
    val isRunning by derivedStateOf {
        scrollState.value.phase.let {
            it == ScrollPhase.Playing || it == ScrollPhase.CountingDown || it == ScrollPhase.Holding
        }
    }
}

@Composable
fun rememberPlaybackStatus(scrollState: State<ScrollState>): PlaybackStatus =
    remember(scrollState) { PlaybackStatus(scrollState) }

/** Feeds real frame timestamps to the engine while it scrolls or counts down (60/90/120 Hz alike). */
@Composable
fun ScrollFrames(needsFrames: Boolean, onFrame: (frameTimeNanos: Long) -> Unit) {
    LaunchedEffect(needsFrames) {
        if (needsFrames) {
            while (true) withFrameNanos(onFrame)
        }
    }
}

/**
 * While reading, the controls fade out after a moment so only the text (and progress) remains; any tap on a
 * control restarts the timer, and pausing brings them back.
 */
@Stable
class AutoHideControls internal constructor(private val haptics: HapticFeedback) {
    var visible by mutableStateOf(true)
        internal set

    internal var interactions by mutableIntStateOf(0)

    /** Wraps a control's action: a haptic tick, and the controls stay a while longer. */
    fun interaction(action: () -> Unit): () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        reveal()
        action()
    }

    /**
     * Shows the controls a while longer, without the haptic tick: for keys pressed away from the screen, as
     * the phone may be on a rig next to the camera's microphone.
     */
    fun reveal() {
        visible = true
        interactions++
    }
}

@Composable
fun rememberAutoHideControls(isRunning: Boolean): AutoHideControls {
    val haptics = LocalHapticFeedback.current
    val controls = remember(haptics) { AutoHideControls(haptics) }
    LaunchedEffect(controls, isRunning, controls.interactions) {
        if (isRunning) {
            delay(CONTROLS_AUTO_HIDE_MILLIS)
            controls.visible = false
        } else {
            controls.visible = true
        }
    }
    return controls
}

/**
 * The script as the reader sees it: the text scrolling past the reading line, the countdown and the timed
 * pause badge. Mirrored when the preferences ask for it.
 */
@Composable
fun TeleprompterText(
    state: TeleprompterUiState,
    scrollState: State<ScrollState>,
    status: PlaybackStatus,
    onMaxOffsetChange: (maxOffsetDp: Float) -> Unit,
    onPausePointsChange: (List<PausePoint>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mirrored = state.preferences.mirrored
    Box(modifier = modifier) {
        ScrollingText(
            markup = state.markup,
            preferences = state.preferences,
            offsetDp = { scrollState.value.offsetDp },
            onMaxOffsetChange = onMaxOffsetChange,
            onPausePointsChange = onPausePointsChange,
            modifier = Modifier
                .fillMaxSize()
                .mirroredIf(mirrored),
        )
        val countdown = status.countdownSecondsLeft
        if (countdown > 0) {
            Countdown(
                seconds = countdown,
                modifier = Modifier
                    .fillMaxSize()
                    .mirroredIf(mirrored),
            )
        }
        val holdSeconds = status.holdSecondsLeft
        if (holdSeconds > 0) {
            HoldBadge(
                seconds = holdSeconds,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .mirroredIf(mirrored),
            )
        }
    }
}

@Composable
private fun ScrollingText(
    markup: ScriptMarkup,
    preferences: ReadingPreferences,
    offsetDp: () -> Float,
    onMaxOffsetChange: (Float) -> Unit,
    onPausePointsChange: (List<PausePoint>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textStyle = preferences.teleprompterTextStyle()
    val lineHeightPx = with(density) { textStyle.lineHeight.toPx() }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    // The eyes rest on the reading line, a third of the way down. The text starts on it, so every line
    // (the first one included) still has room to travel before leaving through the top.
    val readingLinePx = viewportHeightPx * READING_LINE_FRACTION
    val markerColor = MaterialTheme.colorScheme.primary
    // Pauses and reminders keep their brackets but stand out, so they are not read aloud by mistake.
    val markupColor = MaterialTheme.colorScheme.tertiary
    val text = remember(markup, markupColor) {
        buildAnnotatedString {
            append(markup.text)
            val style = SpanStyle(color = markupColor, fontStyle = FontStyle.Italic)
            markup.reminders.forEach { addStyle(style, it.start, it.end) }
            markup.pauses.forEach { addStyle(style, it.start, it.end) }
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewportHeightPx = it.height }
            // Dims what was already read (above) and what is still to come (below) the reading line.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                readingLineMask(size.height, readingLinePx, lineHeightPx)?.let {
                    drawRect(brush = it, blendMode = BlendMode.DstIn)
                }
            },
    ) {
        Text(
            text = text,
            style = textStyle,
            onTextLayout = { layout ->
                // Scrolling stops when the last line reaches the reading line.
                val lastLineTopPx = layout.getLineTop(layout.lineCount - 1)
                onMaxOffsetChange(with(density) { lastLineTopPx.toDp().value })
                // ...and for each pause marker, when the marker's line reaches it.
                onPausePointsChange(
                    markup.pauses.map { pause ->
                        val lineTopPx = layout.getLineTop(layout.getLineForOffset(pause.start))
                        PausePoint(offsetDp = with(density) { lineTopPx.toDp().value }, seconds = pause.seconds)
                    },
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                // Read in the draw phase only: scrolling redraws the layer instead of recomposing.
                .graphicsLayer { translationY = -offsetDp().dp.toPx() }
                .padding(
                    start = TEXT_START_PADDING,
                    end = 16.dp,
                    top = with(density) { readingLinePx.toDp() },
                    bottom = 8.dp,
                ),
        )
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = READING_MARKER_START.roundToPx(),
                        y = (readingLinePx + lineHeightPx * 0.15f).roundToInt(),
                    )
                }
                .size(width = 4.dp, height = with(density) { (lineHeightPx * 0.7f).toDp() })
                .background(markerColor, RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * Alpha mask in viewport coordinates: full opacity on the reading line, dimmer for the text already read
 * above it and slightly dim for the text still to come below it. Null until the viewport is measured.
 */
private fun readingLineMask(height: Float, readingLine: Float, lineHeight: Float): Brush? {
    if (height <= 0f) return null
    val fade = lineHeight * 0.25f
    fun at(y: Float) = (y / height).coerceIn(0f, 1f)
    return Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.12f),
        at(readingLine - fade) to Color.Black.copy(alpha = 0.35f),
        at(readingLine) to Color.Black,
        at(readingLine + lineHeight) to Color.Black,
        at(readingLine + lineHeight + fade) to Color.Black.copy(alpha = 0.6f),
        1f to Color.Black.copy(alpha = 0.45f),
        startY = 0f,
        endY = height,
    )
}

/** Discreet indicator of a timed pause marker: pause icon and the seconds left. */
@Composable
private fun HoldBadge(seconds: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_pause),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = seconds.toString(),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun Countdown(seconds: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = seconds.toString(),
            color = Color.White,
            fontSize = 64.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Thin progress bar; read in the draw phase, so scrolling only redraws it. */
@Composable
fun ReadingProgress(progress: () -> Float, modifier: Modifier = Modifier) {
    val fill = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .drawBehind {
                drawRect(Color.White.copy(alpha = 0.14f))
                drawRect(fill, size = Size(size.width * progress(), size.height))
            },
    )
}

/**
 * Restart, speed −/+, play/pause and close. [extraActions] go right before "close" (the floating window puts
 * its adjust button there).
 */
@Composable
fun PlaybackControls(
    isRunning: Boolean,
    speedDpPerSecond: Float,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extraActions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(PLAYBACK_CONTROLS_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(4.dp))
        ControlIconButton(R.drawable.ic_replay, stringResource(R.string.overlay_restart), onRestart)
        ControlIconButton(R.drawable.ic_remove, stringResource(R.string.overlay_speed_down), onSpeedDown)
        val multiplier = speedMultiplier(speedDpPerSecond)
        val speedDescription = stringResource(R.string.overlay_speed_description, multiplier)
        Text(
            text = stringResource(R.string.speed_multiplier, multiplier),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = 40.dp)
                .semantics { contentDescription = speedDescription },
        )
        ControlIconButton(R.drawable.ic_add, stringResource(R.string.overlay_speed_up), onSpeedUp)
        Spacer(Modifier.weight(1f))
        FilledIconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(PLAY_BUTTON_SIZE),
        ) {
            Icon(
                painter = painterResource(if (isRunning) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = stringResource(if (isRunning) R.string.action_pause else R.string.action_play),
            )
        }
        Spacer(Modifier.weight(1f))
        extraActions()
        ControlIconButton(R.drawable.ic_close, stringResource(R.string.overlay_close), onClose)
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
fun ControlIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(BUTTON_SIZE)) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
        )
    }
}

internal val PLAYBACK_CONTROLS_HEIGHT = 52.dp
private const val CONTROLS_AUTO_HIDE_MILLIS = 2_000L
private val PLAY_BUTTON_SIZE = 44.dp

/** Where the reading line sits, as a fraction of the text area height. */
private const val READING_LINE_FRACTION = 1f / 3f
private val READING_MARKER_START = 8.dp
private val TEXT_START_PADDING = 24.dp

// Compact controls so the floating window can be narrower than the screen (minimum width 300 dp).
private val BUTTON_SIZE = 40.dp
