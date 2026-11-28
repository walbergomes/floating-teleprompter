package com.floatingteleprompter.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.floatingteleprompter.data.prefs.OverlayBoundsKeys
import com.floatingteleprompter.di.OverlayWindowDataStore
import com.floatingteleprompter.domain.model.OverlayBounds
import com.floatingteleprompter.domain.model.ScreenOrientation
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

class DataStoreOverlayBoundsRepository @Inject constructor(
    @OverlayWindowDataStore private val dataStore: DataStore<Preferences>,
) : OverlayBoundsRepository {

    override suspend fun getBounds(orientation: ScreenOrientation): OverlayBounds? {
        val preferences = dataStore.data
            // An unreadable file just means the window opens at its default place.
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .first()
        val keys = OverlayBoundsKeys.of(orientation)
        return OverlayBounds(
            xDp = preferences[keys.x] ?: return null,
            yDp = preferences[keys.y] ?: return null,
            widthDp = preferences[keys.width] ?: return null,
            heightDp = preferences[keys.height] ?: return null,
        )
    }

    override suspend fun saveBounds(orientation: ScreenOrientation, bounds: OverlayBounds) {
        val keys = OverlayBoundsKeys.of(orientation)
        dataStore.edit {
            it[keys.x] = bounds.xDp
            it[keys.y] = bounds.yDp
            it[keys.width] = bounds.widthDp
            it[keys.height] = bounds.heightDp
        }
    }

    override suspend fun clearBounds() {
        dataStore.edit { preferences ->
            ScreenOrientation.entries.map(OverlayBoundsKeys::of).forEach { keys ->
                preferences.remove(keys.x)
                preferences.remove(keys.y)
                preferences.remove(keys.width)
                preferences.remove(keys.height)
            }
        }
    }
}
