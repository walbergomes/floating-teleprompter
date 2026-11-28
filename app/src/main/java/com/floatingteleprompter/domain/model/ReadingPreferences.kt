package com.floatingteleprompter.domain.model

/**
 * How the script is displayed and scrolled in the overlay.
 *
 * @property scrollSpeedDpPerSecond scroll speed in dp per second, so it looks the same on any screen density.
 * @property textColorArgb text color as a packed ARGB int (same format as `android.graphics.Color`).
 * @property backgroundOpacity overlay background alpha, from 0 (transparent) to 1 (opaque).
 * @property mirrored flips the text horizontally, for use with a physical beam-splitter glass.
 * @property countdownSeconds countdown shown before scrolling starts; 0 disables it.
 */
data class ReadingPreferences(
    val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    val scrollSpeedDpPerSecond: Float = DEFAULT_SCROLL_SPEED_DP_PER_SECOND,
    val textColorArgb: Int = DEFAULT_TEXT_COLOR_ARGB,
    val backgroundOpacity: Float = DEFAULT_BACKGROUND_OPACITY,
    val mirrored: Boolean = false,
    val countdownSeconds: Int = DEFAULT_COUNTDOWN_SECONDS,
) {
    companion object {
        val FONT_SIZE_SP_RANGE = 14..72
        const val DEFAULT_FONT_SIZE_SP = 28

        /** 0.2× to 6.0× of the default speed, which the UI shows as 1.0×. */
        val SCROLL_SPEED_DP_PER_SECOND_RANGE = 6f..180f
        const val DEFAULT_SCROLL_SPEED_DP_PER_SECOND = 30f

        const val DEFAULT_TEXT_COLOR_ARGB = 0xFFFFFFFF.toInt()

        val BACKGROUND_OPACITY_RANGE = 0f..1f
        const val DEFAULT_BACKGROUND_OPACITY = 0.7f

        val COUNTDOWN_SECONDS_RANGE = 0..10
        const val DEFAULT_COUNTDOWN_SECONDS = 3
    }
}
