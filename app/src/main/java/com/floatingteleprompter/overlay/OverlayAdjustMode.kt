package com.floatingteleprompter.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floatingteleprompter.R

/** Callbacks of the "adjust window" mode, in screen pixels. */
class OverlayWindowActions(
    val onAdjustStart: () -> Unit,
    val onMove: (dx: Float, dy: Float) -> Unit,
    val onResize: (dWidth: Float, dHeight: Float) -> Unit,
    val onRestore: () -> Unit,
    val onDone: () -> Unit,
)

/**
 * Covers the window while it is being adjusted: dragging anywhere moves it, the large knob at the bottom
 * center resizes it. No handle sits near the window's (and so the screen's) side edges, where Android's back
 * gesture would grab the drag and leave the camera app; the areas are also excluded from system gestures.
 */
@Composable
internal fun AdjustModeLayer(
    actions: OverlayWindowActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val stroke = 2.dp.toPx()
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 8.dp.toPx())),
                    ),
                )
            },
    ) {
        val showHint = maxHeight >= HINT_MIN_WINDOW_HEIGHT
        // Behind the buttons: a drag that does not start on a button moves the window.
        Box(
            modifier = Modifier
                .matchParentSize()
                .systemGestureExclusion()
                .screenDrag(onDrag = actions.onMove),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (showHint) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_open_with),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.overlay_adjust_hint),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = actions.onRestore) {
                    Text(stringResource(R.string.action_restore), color = Color.White)
                }
                Button(onClick = onDone) {
                    Text(stringResource(R.string.action_done))
                }
            }
            ResizeKnob(onResize = actions.onResize)
        }
    }
}

/** Up/down changes the height; sideways changes the width on both sides, so the window stays centered. */
@Composable
private fun ResizeKnob(onResize: (dWidth: Float, dHeight: Float) -> Unit) {
    val description = stringResource(R.string.overlay_adjust_resize)
    Row(
        modifier = Modifier
            .size(width = 88.dp, height = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.primary)
            .systemGestureExclusion()
            .semantics { contentDescription = description }
            .screenDrag(onDrag = { dx, dy -> onResize(dx * 2, dy) }),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_resize_vertical),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
        Icon(
            painter = painterResource(R.drawable.ic_resize_horizontal),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

private val HINT_MIN_WINDOW_HEIGHT = 170.dp
