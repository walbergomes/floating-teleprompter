package com.floatingteleprompter.overlay

import androidx.annotation.DrawableRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.tooling.preview.Preview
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

data class OverlayUiState(
    val scriptTitle: String,
    val scriptContent: String,
    val preferences: ReadingPreferences,
    /** Pauses and reminders of [scriptContent], parsed once per script. */
    val markup: ScriptMarkup = ScriptMarkup.parse(scriptContent),
)

@Composable
fun OverlayContent(
    state: OverlayUiState,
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

    // Derived values recompose only when they change, not on every scrolled frame.
    val needsFrames by remember(scrollState) { derivedStateOf { scrollState.value.needsFrames } }
    val countdown by remember(scrollState) { derivedStateOf { scrollState.value.countdownSecondsLeft } }
    val speed by remember(scrollState) { derivedStateOf { scrollState.value.speedDpPerSecond } }
    val holdSeconds by remember(scrollState) { derivedStateOf { scrollState.value.holdSecondsLeft } }
    val isRunning by remember(scrollState) {
        derivedStateOf {
            scrollState.value.phase.let {
                it == ScrollPhase.Playing || it == ScrollPhase.CountingDown || it == ScrollPhase.Holding
            }
        }
    }

    // While reading, the controls fade out after a moment so only the text (and progress) remains; any tap
    // on a control restarts the timer, and pausing brings them back.
    val haptics = LocalHapticFeedback.current
    var controlsVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    LaunchedEffect(isRunning, interactions) {
        if (isRunning) {
            delay(CONTROLS_AUTO_HIDE_MILLIS)
            controlsVisible = false
        } else {
            controlsVisible = true
        }
    }
    val interact: (() -> Unit) -> () -> Unit = { action ->
        {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            controlsVisible = true
            interactions++
            action()
        }
    }
    val togglePlayPause = interact(onTogglePlayPause)
    val tapToToggleLabel = stringResource(R.string.overlay_tap_to_toggle)

    // Adjust mode: the text stays visible, the controls give way to the move/resize handles, and "Restaurar" /
    // "Pronto" sit over the text. The position is also saved every time a handle is released.
    val finishAdjusting = {
        adjusting = false
        windowActions.onSave()
    }
    val accent = MaterialTheme.colorScheme.primary

    // Feeds real frame timestamps to the engine while it scrolls or counts down (60/90/120 Hz alike).
    LaunchedEffect(needsFrames) {
        if (needsFrames) {
            while (true) withFrameNanos(onFrame)
        }
    }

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
            ScrollingText(
                markup = state.markup,
                preferences = state.preferences,
                offsetDp = { scrollState.value.offsetDp },
                onMaxOffsetChange = onMaxOffsetChange,
                onPausePointsChange = onPausePointsChange,
                // Only the reading content is mirrored; the controls are tapped directly on the phone.
                modifier = Modifier
                    .fillMaxSize()
                    .mirroredIf(state.preferences.mirrored),
            )
            if (countdown > 0) {
                Countdown(
                    seconds = countdown,
                    modifier = Modifier
                        .fillMaxSize()
                        .mirroredIf(state.preferences.mirrored),
                )
            }
            if (holdSeconds > 0) {
                HoldBadge(
                    seconds = holdSeconds,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .mirroredIf(state.preferences.mirrored),
                )
            }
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
                .height(CONTROLS_HEIGHT)
                .clickable(
                    enabled = !controlsVisible && !adjusting,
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
            androidx.compose.animation.AnimatedVisibility(visible = controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                OverlayControls(
                    isRunning = isRunning,
                    speedDpPerSecond = speed,
                    onRestart = interact(onRestart),
                    onSpeedDown = interact(onSpeedDown),
                    onSpeedUp = interact(onSpeedUp),
                    onTogglePlayPause = togglePlayPause,
                    onAdjust = interact {
                        windowActions.onAdjustStart()
                        adjusting = true
                    },
                    onClose = onClose,
                )
            }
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

@Composable
private fun OverlayControls(
    isRunning: Boolean,
    speedDpPerSecond: Float,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onAdjust: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CONTROLS_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(4.dp))
        OverlayIconButton(R.drawable.ic_replay, stringResource(R.string.overlay_restart), onRestart)
        OverlayIconButton(R.drawable.ic_remove, stringResource(R.string.overlay_speed_down), onSpeedDown)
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
        OverlayIconButton(R.drawable.ic_add, stringResource(R.string.overlay_speed_up), onSpeedUp)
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
        // Moving/resizing lives in a separate mode: no drag handle near the screen edges, where Android's
        // back gesture would take the drag and leave the camera app.
        OverlayIconButton(R.drawable.ic_open_in_full, stringResource(R.string.overlay_adjust), onAdjust)
        OverlayIconButton(R.drawable.ic_close, stringResource(R.string.overlay_close), onClose)
        Spacer(Modifier.width(4.dp))
    }
}

/** Thin bar between the text and the controls; read in the draw phase, so scrolling only redraws it. */
@Composable
private fun ReadingProgress(progress: () -> Float) {
    val fill = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .drawBehind {
                drawRect(Color.White.copy(alpha = 0.14f))
                drawRect(fill, size = Size(size.width * progress(), size.height))
            },
    )
}

@Composable
private fun OverlayIconButton(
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

private val CONTROLS_HEIGHT = 52.dp
private const val CONTROLS_AUTO_HIDE_MILLIS = 2_000L
private val PLAY_BUTTON_SIZE = 44.dp

/** Where the reading line sits, as a fraction of the text area height. */
private const val READING_LINE_FRACTION = 1f / 3f
private val READING_MARKER_START = 8.dp
private val TEXT_START_PADDING = 24.dp

// Compact controls so the window can be narrower than the screen (minimum width 300 dp).
private val BUTTON_SIZE = 40.dp

@Preview(widthDp = 400, heightDp = 200)
@Composable
private fun OverlayContentPreview() {
    OverlayContent(
        state = OverlayUiState(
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
