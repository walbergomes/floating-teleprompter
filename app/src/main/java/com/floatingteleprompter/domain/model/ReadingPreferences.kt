package com.floatingteleprompter.domain.model

/**
 * How the script is displayed and scrolled. The floating window and the full screen share most of it; the full
 * screen, read from farther away, has its own font size, speed and orientation.
 *
 * @property scrollSpeedDpPerSecond scroll speed in dp per second, so it looks the same on any screen density.
 * @property textColorArgb text color as a packed ARGB int (same format as `android.graphics.Color`).
 * @property backgroundOpacity overlay background alpha, from 0 (transparent) to 1 (opaque).
 * @property mirrored flips the text horizontally, for use with a physical beam-splitter glass.
 * @property countdownSeconds countdown shown before scrolling starts; 0 disables it.
 * @property fullScreenFontSizeSp font size in the full-screen mode.
 * @property fullScreenScrollSpeedDpPerSecond scroll speed in the full-screen mode (bigger text needs its own).
 * @property fullScreenOrientation orientation of the full-screen mode.
 */
data class ReadingPreferences(
    val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    val scrollSpeedDpPerSecond: Float = DEFAULT_SCROLL_SPEED_DP_PER_SECOND,
    val textColorArgb: Int = DEFAULT_TEXT_COLOR_ARGB,
    val backgroundOpacity: Float = DEFAULT_BACKGROUND_OPACITY,
    val mirrored: Boolean = false,
    val countdownSeconds: Int = DEFAULT_COUNTDOWN_SECONDS,
    val fullScreenFontSizeSp: Int = DEFAULT_FULL_SCREEN_FONT_SIZE_SP,
    val fullScreenScrollSpeedDpPerSecond: Float = DEFAULT_FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND,
    val fullScreenOrientation: FullScreenOrientation = FullScreenOrientation.Auto,
) {
    /**
     * The preferences as [mode] uses them: in full screen, [fontSizeSp] and [scrollSpeedDpPerSecond] hold the
     * full screen's own values, so the text style and the scrolling don't need to know the mode.
     */
    fun forMode(mode: TeleprompterMode): ReadingPreferences = when (mode) {
        TeleprompterMode.FloatingWindow -> this
        TeleprompterMode.FullScreen -> copy(
            fontSizeSp = fullScreenFontSizeSp,
            scrollSpeedDpPerSecond = fullScreenScrollSpeedDpPerSecond,
        )
    }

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

        /** The full screen is read from 1–2 m away, often through a teleprompter glass. */
        val FULL_SCREEN_FONT_SIZE_SP_RANGE = 28..120
        const val DEFAULT_FULL_SCREEN_FONT_SIZE_SP = 56
        const val FULL_SCREEN_FONT_SIZE_STEP_SP = 4

        /** Same range as [SCROLL_SPEED_DP_PER_SECOND_RANGE]; faster by default, as the lines are taller. */
        const val DEFAULT_FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND = 45f
    }
}
