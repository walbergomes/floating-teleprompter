package com.floatingteleprompter.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.floatingteleprompter.data.prefs.ReadingPreferencesKeys as Keys
import com.floatingteleprompter.domain.model.FullScreenOrientation
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.BACKGROUND_OPACITY_RANGE
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.COUNTDOWN_SECONDS_RANGE
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.DEFAULT_FULL_SCREEN_FONT_SIZE_SP
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.FONT_SIZE_SP_RANGE
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.FULL_SCREEN_FONT_SIZE_SP_RANGE
import com.floatingteleprompter.domain.model.ReadingPreferences.Companion.SCROLL_SPEED_DP_PER_SECOND_RANGE
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreReadingPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ReadingPreferencesRepository {

    override val readingPreferences: Flow<ReadingPreferences> = dataStore.data
        // A corrupted/unreadable file must not crash the app: fall back to defaults.
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toReadingPreferences() }
        .distinctUntilChanged()

    override suspend fun setFontSizeSp(fontSizeSp: Int) {
        dataStore.edit { it[Keys.FONT_SIZE_SP] = fontSizeSp.coerceIn(FONT_SIZE_SP_RANGE) }
    }

    override suspend fun setScrollSpeed(dpPerSecond: Float) {
        dataStore.edit {
            it[Keys.SCROLL_SPEED_DP_PER_SECOND] = dpPerSecond.coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE)
        }
    }

    override suspend fun setTextColor(argb: Int) {
        dataStore.edit { it[Keys.TEXT_COLOR_ARGB] = argb }
    }

    override suspend fun setBackgroundOpacity(opacity: Float) {
        dataStore.edit { it[Keys.BACKGROUND_OPACITY] = opacity.coerceIn(BACKGROUND_OPACITY_RANGE) }
    }

    override suspend fun setMirrored(mirrored: Boolean) {
        dataStore.edit { it[Keys.MIRRORED] = mirrored }
    }

    override suspend fun setCountdownSeconds(seconds: Int) {
        dataStore.edit { it[Keys.COUNTDOWN_SECONDS] = seconds.coerceIn(COUNTDOWN_SECONDS_RANGE) }
    }

    override suspend fun adjustFullScreenFontSizeSp(deltaSp: Int) {
        dataStore.edit {
            val current = (it[Keys.FULL_SCREEN_FONT_SIZE_SP] ?: DEFAULT_FULL_SCREEN_FONT_SIZE_SP)
                .coerceIn(FULL_SCREEN_FONT_SIZE_SP_RANGE)
            it[Keys.FULL_SCREEN_FONT_SIZE_SP] = (current + deltaSp).coerceIn(FULL_SCREEN_FONT_SIZE_SP_RANGE)
        }
    }

    override suspend fun setFullScreenScrollSpeed(dpPerSecond: Float) {
        dataStore.edit {
            it[Keys.FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND] = dpPerSecond.coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE)
        }
    }

    override suspend fun setFullScreenOrientation(orientation: FullScreenOrientation) {
        dataStore.edit { it[Keys.FULL_SCREEN_ORIENTATION] = orientation.name }
    }

    override suspend fun save(preferences: ReadingPreferences) {
        dataStore.edit {
            it[Keys.FONT_SIZE_SP] = preferences.fontSizeSp.coerceIn(FONT_SIZE_SP_RANGE)
            it[Keys.SCROLL_SPEED_DP_PER_SECOND] =
                preferences.scrollSpeedDpPerSecond.coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE)
            it[Keys.TEXT_COLOR_ARGB] = preferences.textColorArgb
            it[Keys.BACKGROUND_OPACITY] = preferences.backgroundOpacity.coerceIn(BACKGROUND_OPACITY_RANGE)
            it[Keys.MIRRORED] = preferences.mirrored
            it[Keys.COUNTDOWN_SECONDS] = preferences.countdownSeconds.coerceIn(COUNTDOWN_SECONDS_RANGE)
            it[Keys.FULL_SCREEN_FONT_SIZE_SP] =
                preferences.fullScreenFontSizeSp.coerceIn(FULL_SCREEN_FONT_SIZE_SP_RANGE)
            it[Keys.FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND] =
                preferences.fullScreenScrollSpeedDpPerSecond.coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE)
            it[Keys.FULL_SCREEN_ORIENTATION] = preferences.fullScreenOrientation.name
        }
    }

    // Stored values are clamped on read too, so narrowing a range in a future version stays safe.
    private fun Preferences.toReadingPreferences(): ReadingPreferences {
        val defaults = ReadingPreferences()
        return ReadingPreferences(
            fontSizeSp = (this[Keys.FONT_SIZE_SP] ?: defaults.fontSizeSp)
                .coerceIn(FONT_SIZE_SP_RANGE),
            scrollSpeedDpPerSecond = (this[Keys.SCROLL_SPEED_DP_PER_SECOND] ?: defaults.scrollSpeedDpPerSecond)
                .coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE),
            textColorArgb = this[Keys.TEXT_COLOR_ARGB] ?: defaults.textColorArgb,
            backgroundOpacity = (this[Keys.BACKGROUND_OPACITY] ?: defaults.backgroundOpacity)
                .coerceIn(BACKGROUND_OPACITY_RANGE),
            mirrored = this[Keys.MIRRORED] ?: defaults.mirrored,
            countdownSeconds = (this[Keys.COUNTDOWN_SECONDS] ?: defaults.countdownSeconds)
                .coerceIn(COUNTDOWN_SECONDS_RANGE),
            fullScreenFontSizeSp = (this[Keys.FULL_SCREEN_FONT_SIZE_SP] ?: defaults.fullScreenFontSizeSp)
                .coerceIn(FULL_SCREEN_FONT_SIZE_SP_RANGE),
            fullScreenScrollSpeedDpPerSecond =
                (this[Keys.FULL_SCREEN_SCROLL_SPEED_DP_PER_SECOND] ?: defaults.fullScreenScrollSpeedDpPerSecond)
                    .coerceIn(SCROLL_SPEED_DP_PER_SECOND_RANGE),
            // An unknown name (e.g. written by a newer version) falls back to the default.
            fullScreenOrientation = FullScreenOrientation.entries
                .firstOrNull { it.name == this[Keys.FULL_SCREEN_ORIENTATION] }
                ?: defaults.fullScreenOrientation,
        )
    }
}
