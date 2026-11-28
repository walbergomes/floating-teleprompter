package com.floatingteleprompter.testing

import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.domain.model.FullScreenOrientation
import com.floatingteleprompter.domain.model.ReadingPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory preferences; unlike the DataStore implementation it does not clamp values. */
class FakeReadingPreferencesRepository(
    initial: ReadingPreferences = ReadingPreferences(),
) : ReadingPreferencesRepository {

    private val preferences = MutableStateFlow(initial)

    override val readingPreferences: StateFlow<ReadingPreferences> = preferences

    override suspend fun setFontSizeSp(fontSizeSp: Int) = preferences.update { it.copy(fontSizeSp = fontSizeSp) }

    override suspend fun setScrollSpeed(dpPerSecond: Float) =
        preferences.update { it.copy(scrollSpeedDpPerSecond = dpPerSecond) }

    override suspend fun setTextColor(argb: Int) = preferences.update { it.copy(textColorArgb = argb) }

    override suspend fun setBackgroundOpacity(opacity: Float) =
        preferences.update { it.copy(backgroundOpacity = opacity) }

    override suspend fun setMirrored(mirrored: Boolean) = preferences.update { it.copy(mirrored = mirrored) }

    override suspend fun setCountdownSeconds(seconds: Int) = preferences.update { it.copy(countdownSeconds = seconds) }

    override suspend fun adjustFullScreenFontSizeSp(deltaSp: Int) =
        preferences.update { it.copy(fullScreenFontSizeSp = it.fullScreenFontSizeSp + deltaSp) }

    override suspend fun setFullScreenScrollSpeed(dpPerSecond: Float) =
        preferences.update { it.copy(fullScreenScrollSpeedDpPerSecond = dpPerSecond) }

    override suspend fun setFullScreenOrientation(orientation: FullScreenOrientation) =
        preferences.update { it.copy(fullScreenOrientation = orientation) }

    override suspend fun save(preferences: ReadingPreferences) {
        this.preferences.value = preferences
    }
}
