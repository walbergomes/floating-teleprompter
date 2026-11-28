package com.floatingteleprompter.data.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * DataStore keys for [com.floatingteleprompter.domain.model.ReadingPreferences].
 *
 * The key names are persisted on the user's device: never rename one without migrating the stored value.
 */
internal object ReadingPreferencesKeys {
    const val FILE_NAME = "reading_preferences"

    val FONT_SIZE_SP = intPreferencesKey("fontSizeSp")
    val SCROLL_SPEED_DP_PER_SECOND = floatPreferencesKey("scrollSpeedDpPerSecond")
    val TEXT_COLOR_ARGB = intPreferencesKey("textColorArgb")
    val BACKGROUND_OPACITY = floatPreferencesKey("backgroundOpacity")
    val MIRRORED = booleanPreferencesKey("mirrored")
    val COUNTDOWN_SECONDS = intPreferencesKey("countdownSeconds")
    val FULL_SCREEN_FONT_SIZE_SP = intPreferencesKey("fullScreenFontSizeSp")
    val FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND = floatPreferencesKey("fullScreenScrollSpeedDpPerSecond")

    /** A [com.floatingteleprompter.domain.model.FullScreenOrientation] name. */
    val FULL_SCREEN_ORIENTATION = stringPreferencesKey("fullScreenOrientation")
}
