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
 * Every rule takes the area the window must stay in (decided by the caller, e.g. the screen minus the navigation
 * bar): the window always stays fully inside it, and never gets smaller than the minimum size (unless the area
 * itself is).
 */
class OverlayGeometry(
    private val minWidth: Float,
    private val minHeight: Float,
) {

    /** Full-width strip at the top of [area] (right below the front camera, for the default area). */
    fun defaultRect(area: WindowRect, defaultHeight: Float): WindowRect =
        fit(WindowRect(area.x, area.y, area.width, defaultHeight), area)

    /** Shrinks the window to [area] if needed, then moves it fully inside. */
    fun fit(rect: WindowRect, area: WindowRect): WindowRect {
        val width = rect.width.coerceIn(minOf(minWidth, area.width), area.width)
        val height = rect.height.coerceIn(minOf(minHeight, area.height), area.height)
        return WindowRect(
            x = rect.x.coerceIn(area.x, area.right - width),
            y = rect.y.coerceIn(area.y, area.bottom - height),
            width = width,
            height = height,
        )
    }

    /** Moves by the finger delta, stopping at the edges of [area]. */
    fun move(rect: WindowRect, dx: Float, dy: Float, area: WindowRect): WindowRect =
        fit(rect.copy(x = rect.x + dx, y = rect.y + dy), area)

    /**
     * Resizes keeping the top edge and the horizontal center in place: the width grows or shrinks on both
     * sides (so a window centered under the camera stays centered), the height towards the bottom.
     */
    fun resizeCentered(rect: WindowRect, dWidth: Float, dHeight: Float, area: WindowRect): WindowRect {
        val centerX = rect.x + rect.width / 2
        val maxWidth = 2 * minOf(centerX - area.x, area.right - centerX)
        val maxHeight = area.bottom - rect.y
        val width = (rect.width + dWidth).coerceIn(minOf(minWidth, maxWidth), maxWidth)
        return WindowRect(
            x = centerX - width / 2,
            y = rect.y,
            width = width,
            height = (rect.height + dHeight).coerceIn(minOf(minHeight, maxHeight), maxHeight),
        )
    }
}
