package com.floatingteleprompter.overlay

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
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
    /** Remembers the current position and size (called whenever a handle is released and on "Pronto"). */
    val onSave: () -> Unit,
    /** Back to the default place (the strip right below the camera). */
    val onRestore: () -> Unit,
)

/** Dashed outline that tells the window is being adjusted. */
internal fun Modifier.adjustModeOutline(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 2.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(16.dp.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 8.dp.toPx()))),
    )
}

/**
 * The only two controls of the adjust mode, in the bottom corners: hold and drag "move" to move the window,
 * hold and drag "resize" to resize it (the corner follows the finger). Both stay [HANDLE_SIDE_INSET] away from
 * the window's sides, so even a full-width window keeps them out of Android's edge back gesture zone; they are
 * also excluded from system gestures.
 */
@Composable
internal fun AdjustHandles(actions: OverlayWindowActions, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = HANDLE_SIDE_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DragHandle(
            iconRes = R.drawable.ic_move,
            description = stringResource(R.string.overlay_adjust_move),
            onDrag = actions.onMove,
            onRelease = actions.onSave,
        )
        Spacer(Modifier.weight(1f))
        DragHandle(
            iconRes = R.drawable.ic_resize,
            description = stringResource(R.string.overlay_adjust_resize),
            // The window grows on both sides (staying centered), so this corner moves 1:1 with the finger.
            onDrag = { dx, dy -> actions.onResize(dx * 2, dy) },
            onRelease = actions.onSave,
        )
    }
}

/** "Restaurar" and "Pronto", centered over the text while the window is being adjusted. */
@Composable
internal fun AdjustActions(onRestore: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = onRestore) {
            Text(stringResource(R.string.action_restore))
        }
        Button(onClick = onDone) {
            Text(stringResource(R.string.action_done))
        }
    }
}

/** A square handle to hold and drag; filled with the accent color while the finger is on it. */
@Composable
private fun DragHandle(
    @DrawableRes iconRes: Int,
    description: String,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onRelease: () -> Unit,
) {
    var active by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(HANDLE_SIZE)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) colors.primary else Color.Black.copy(alpha = 0.72f))
            .systemGestureExclusion()
            .semantics { contentDescription = description }
            .screenDrag(
                onDrag = onDrag,
                onActiveChange = {
                    active = it
                    if (!it) onRelease()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) colors.onPrimary else colors.primary,
            modifier = Modifier.size(28.dp),
        )
    }
}

private val HANDLE_SIZE = 52.dp

/** Distance from the window's sides: the edge back gesture zone is up to ~40 dp at the highest sensitivity. */
private val HANDLE_SIDE_INSET = 48.dp
