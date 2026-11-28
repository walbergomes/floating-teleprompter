package com.floatingteleprompter.overlay

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.floatingteleprompter.domain.model.ReadingPreferences

private const val LINE_HEIGHT_MULTIPLIER = 1.3f

/** Script text style, shared by the floating window and the settings preview so both look the same. */
fun ReadingPreferences.teleprompterTextStyle(): TextStyle = TextStyle(
    color = Color(textColorArgb),
    fontSize = fontSizeSp.sp,
    lineHeight = (fontSizeSp * LINE_HEIGHT_MULTIPLIER).sp,
)

/** Semi-transparent background behind the script text. */
fun ReadingPreferences.teleprompterBackground(): Color = Color.Black.copy(alpha = backgroundOpacity)
