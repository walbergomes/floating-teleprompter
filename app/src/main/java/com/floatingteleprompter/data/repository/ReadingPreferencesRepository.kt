package com.floatingteleprompter.data.repository

import com.floatingteleprompter.domain.model.ReadingPreferences
import kotlinx.coroutines.flow.Flow

/**
 * Persisted reading preferences. Setters clamp values to the ranges declared in [ReadingPreferences].
 */
interface ReadingPreferencesRepository {

    val readingPreferences: Flow<ReadingPreferences>

    suspend fun setFontSizeSp(fontSizeSp: Int)

    suspend fun setScrollSpeed(dpPerSecond: Float)

    suspend fun setTextColor(argb: Int)

    suspend fun setBackgroundOpacity(opacity: Float)

    suspend fun setMirrored(mirrored: Boolean)

    suspend fun setCountdownSeconds(seconds: Int)

    /** Saves every preference in a single write (clamped like the individual setters). */
    suspend fun save(preferences: ReadingPreferences)
}
