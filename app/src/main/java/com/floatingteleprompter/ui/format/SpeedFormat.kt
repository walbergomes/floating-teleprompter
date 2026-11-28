package com.floatingteleprompter.ui.format

import com.floatingteleprompter.domain.model.ReadingPreferences
import java.text.NumberFormat
import java.util.Locale

/**
 * The scroll speed as a multiple of the default speed, with one decimal in the user's locale ("1,0" in
 * pt-BR). The internal unit (dp/s) means nothing to the user; "1,5×" reads naturally.
 */
fun speedMultiplier(dpPerSecond: Float, locale: Locale = Locale.getDefault()): String =
    NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(dpPerSecond / ReadingPreferences.DEFAULT_SCROLL_SPEED_DP_PER_SECOND)
