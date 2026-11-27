package com.floatingteleprompter.overlay

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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

private const val LINE_HEIGHT_MULTIPLIER = 1.3f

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
                color = Color.Black.copy(alpha = state.preferences.backgroundOpacity),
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
    Box(modifier = modifier.clipToBounds()) {
        Text(
            text = text,
            color = Color(preferences.textColorArgb),
            fontSize = preferences.fontSizeSp.sp,
            lineHeight = (preferences.fontSizeSp * LINE_HEIGHT_MULTIPLIER).sp,
            onTextLayout = { layout ->
                // The reader's eyes stay at the top of the window (next to the camera), so the text can
                // scroll until its last line reaches the top.
                val lastLineTopPx = layout.getLineTop(layout.lineCount - 1)
                onMaxOffsetChange(with(density) { lastLineTopPx.toDp().value })
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                // Read in the draw phase only: scrolling redraws the layer instead of recomposing.
                .graphicsLayer { translationY = -offsetDp().dp.toPx() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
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
    speedDpPerSecond: Int,
    onRestart: () -> Unit,
    onSpeedDown: () -> Unit,
    onSpeedUp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CONTROLS_HEIGHT)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
    }
}

@Composable
private fun OverlayIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
        )
    }
}

private val CONTROLS_HEIGHT = 44.dp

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
    )
}
