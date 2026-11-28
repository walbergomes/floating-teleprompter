package com.floatingteleprompter.overlay

/** A rectangle in screen pixels, from the top-left corner of the screen. */
data class WindowRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val bottom: Float get() = y + height
}

/**
 * Placement rules for the floating window, in pixels, independent of Android.
 *
 * The safe area is the screen minus the status bar, the navigation bar and the camera cutout: the window
 * always stays fully inside it, and never gets smaller than the minimum size (unless the area itself is).
 */
class OverlayGeometry(
    private val minWidth: Float,
    private val minHeight: Float,
) {

    /** Full-width strip at the top of the safe area, right below the front camera. */
    fun defaultRect(safeArea: WindowRect, defaultHeight: Float): WindowRect =
        fit(WindowRect(safeArea.x, safeArea.y, safeArea.width, defaultHeight), safeArea)

    /** Shrinks the window to the safe area if needed, then moves it fully inside. */
    fun fit(rect: WindowRect, safeArea: WindowRect): WindowRect {
        val width = rect.width.coerceIn(minOf(minWidth, safeArea.width), safeArea.width)
        val height = rect.height.coerceIn(minOf(minHeight, safeArea.height), safeArea.height)
        return WindowRect(
            x = rect.x.coerceIn(safeArea.x, safeArea.right - width),
            y = rect.y.coerceIn(safeArea.y, safeArea.bottom - height),
            width = width,
            height = height,
        )
    }

    /** Moves by the finger delta, stopping at the edges of the safe area. */
    fun move(rect: WindowRect, dx: Float, dy: Float, safeArea: WindowRect): WindowRect =
        fit(rect.copy(x = rect.x + dx, y = rect.y + dy), safeArea)

    /** Resizes from the bottom-right corner: the top-left corner stays where it is. */
    fun resize(rect: WindowRect, dWidth: Float, dHeight: Float, safeArea: WindowRect): WindowRect {
        val maxWidth = safeArea.right - rect.x
        val maxHeight = safeArea.bottom - rect.y
        return rect.copy(
            width = (rect.width + dWidth).coerceIn(minOf(minWidth, maxWidth), maxWidth),
            height = (rect.height + dHeight).coerceIn(minOf(minHeight, maxHeight), maxHeight),
        )
    }
}
