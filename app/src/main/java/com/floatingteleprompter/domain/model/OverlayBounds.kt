package com.floatingteleprompter.domain.model

enum class ScreenOrientation { Portrait, Landscape }

/**
 * Position and size of the floating window, in dp from the top-left corner of the screen.
 * Stored per [ScreenOrientation] and always fitted to the visible screen area before use.
 */
data class OverlayBounds(
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
)
