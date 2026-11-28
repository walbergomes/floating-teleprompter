package com.floatingteleprompter.overlay

import android.view.MotionEvent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import kotlin.math.roundToInt

data class OverlayUiState(
    val scriptTitle: String,
    val scriptContent: String,
    val preferences: ReadingPreferences,
)

@Composable
fun OverlayContent(
    state: OverlayUiState,
    scrollState: State<ScrollState>,
    onFrame: (frameTimeNanos: Long) -> Unit,
    onMaxOffsetChange: (maxOffsetDp: Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onClose: () -> Unit,
    onMove: (dx: Float, dy: Float) -> Unit,
    onResize: (dWidth: Float, dHeight: Float) -> Unit,
    onWindowGestureEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Derived values recompose only when they change, not on every scrolled frame.
    val needsFrames by remember(scrollState) { derivedStateOf { scrollState.value.needsFrames } }
    val countdown by remember(scrollState) { derivedStateOf { scrollState.value.countdownSecondsLeft } }
    val speed by remember(scrollState) { derivedStateOf { scrollState.value.speedDpPerSecond.roundToInt() } }
    val isRunning by remember(scrollState) {
        derivedStateOf { scrollState.value.phase.let { it == ScrollPhase.Playing || it == ScrollPhase.CountingDown } }
    }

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
            ),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            ScrollingText(
                text = state.scriptContent,
                preferences = state.preferences,
                offsetDp = { scrollState.value.offsetDp },
                onMaxOffsetChange = onMaxOffsetChange,
                modifier = Modifier.fillMaxSize(),
            )
            if (countdown > 0) {
                Countdown(seconds = countdown, modifier = Modifier.fillMaxSize())
            }
        }
        OverlayControls(
            isRunning = isRunning,
            speedDpPerSecond = speed,
            onRestart = onRestart,
            onSpeedDown = onSpeedDown,
            onSpeedUp = onSpeedUp,
            onTogglePlayPause = onTogglePlayPause,
            onClose = onClose,
            onMove = onMove,
            onResize = onResize,
            onWindowGestureEnd = onWindowGestureEnd,
        )
    }
}

@Composable
private fun ScrollingText(
    text: String,
    preferences: ReadingPreferences,
    offsetDp: () -> Float,
    onMaxOffsetChange: (Float) -> Unit,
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
    speedDpPerSecond: Int,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onResize: (Float, Float) -> Unit,
    onWindowGestureEnd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CONTROLS_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Dedicated handles, so a tap on a button never turns into moving the window by accident.
        WindowHandle(R.drawable.ic_drag_indicator, stringResource(R.string.overlay_move), onMove, onWindowGestureEnd)
        OverlayIconButton(R.drawable.ic_replay, stringResource(R.string.overlay_restart), onRestart)
        OverlayIconButton(R.drawable.ic_remove, stringResource(R.string.overlay_speed_down), onSpeedDown)
        val speedDescription = stringResource(R.string.overlay_speed_description, speedDpPerSecond)
        Text(
            text = speedDpPerSecond.toString(),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = 32.dp)
                .semantics { contentDescription = speedDescription },
        )
        OverlayIconButton(R.drawable.ic_add, stringResource(R.string.overlay_speed_up), onSpeedUp)
        Spacer(Modifier.weight(1f))
        OverlayIconButton(
            iconRes = if (isRunning) R.drawable.ic_pause else R.drawable.ic_play,
            contentDescription = stringResource(if (isRunning) R.string.action_pause else R.string.action_play),
            onClick = onTogglePlayPause,
        )
        Spacer(Modifier.weight(1f))
        OverlayIconButton(R.drawable.ic_close, stringResource(R.string.overlay_close), onClose)
        WindowHandle(R.drawable.ic_resize_grip, stringResource(R.string.overlay_resize), onResize, onWindowGestureEnd)
    }
}

/**
 * Reports finger movement in absolute screen pixels (MotionEvent raw coordinates). Positions relative to the
 * window would shift as the window itself moves under the finger, making it lag behind and jitter.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WindowHandle(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val lastPosition = remember { FloatArray(2) }
    Box(
        modifier = Modifier
            .width(HANDLE_WIDTH)
            .fillMaxHeight()
            .semantics { this.contentDescription = contentDescription }
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastPosition[0] = event.rawX
                        lastPosition[1] = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        onDrag(event.rawX - lastPosition[0], event.rawY - lastPosition[1])
                        lastPosition[0] = event.rawX
                        lastPosition[1] = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        onDragEnd()
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
        )
    }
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

private val CONTROLS_HEIGHT = 44.dp

/** Where the reading line sits, as a fraction of the text area height. */
private const val READING_LINE_FRACTION = 1f / 3f
private val READING_MARKER_START = 8.dp
private val TEXT_START_PADDING = 24.dp

// Compact controls so the window can be narrower than the screen (minimum width 300 dp).
private val BUTTON_SIZE = 40.dp
private val HANDLE_WIDTH = 28.dp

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
        onTogglePlayPause = {},
        onRestart = {},
        onSpeedDown = {},
        onSpeedUp = {},
        onClose = {},
        onMove = { _, _ -> },
        onResize = { _, _ -> },
        onWindowGestureEnd = {},
    )
}
