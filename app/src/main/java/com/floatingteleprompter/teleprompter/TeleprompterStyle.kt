package com.floatingteleprompter.teleprompter

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.floatingteleprompter.domain.model.ReadingPreferences

private const val LINE_HEIGHT_MULTIPLIER = 1.3f

/** Script text style, shared by the floating window, the full screen and the settings preview. */
fun ReadingPreferences.teleprompterTextStyle(): TextStyle = TextStyle(
    color = Color(textColorArgb),
    fontSize = fontSizeSp.sp,
    lineHeight = (fontSizeSp * LINE_HEIGHT_MULTIPLIER).sp,
)

/** Flips the content horizontally, for a physical teleprompter where the text is read through a mirror glass. */
fun Modifier.mirroredIf(mirrored: Boolean): Modifier = if (mirrored) graphicsLayer(scaleX = -1f) else this

/** Semi-transparent background behind the script text. */
fun ReadingPreferences.teleprompterBackground(): Color = Color.Black.copy(alpha = backgroundOpacity)
