package com.floatingteleprompter.overlay

import android.view.MotionEvent
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInteropFilter

/**
 * Reports finger movement in absolute screen pixels (MotionEvent raw coordinates), for gestures that move or
 * resize the window itself: coordinates relative to the window shift as the window moves under the finger,
 * which would make it lag behind and jitter.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.screenDrag(
    onDrag: (dx: Float, dy: Float) -> Unit,
    onActiveChange: (active: Boolean) -> Unit = {},
): Modifier = composed {
    val lastPosition = remember { FloatArray(2) }
    pointerInteropFilter { event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastPosition[0] = event.rawX
                lastPosition[1] = event.rawY
                onActiveChange(true)
                true
            }
            MotionEvent.ACTION_MOVE -> {
                onDrag(event.rawX - lastPosition[0], event.rawY - lastPosition[1])
                lastPosition[0] = event.rawX
                lastPosition[1] = event.rawY
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                onActiveChange(false)
                true
            }
            else -> false
        }
    }
}
