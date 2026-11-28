package com.floatingteleprompter.data.prefs

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.floatPreferencesKey
import com.floatingteleprompter.domain.model.ScreenOrientation

/**
 * DataStore keys for [com.floatingteleprompter.domain.model.OverlayBounds], one set per orientation.
 *
 * The key names are persisted on the user's device: never rename one without migrating the stored value.
 */
internal class OverlayBoundsKeys private constructor(prefix: String) {
    val x: Preferences.Key<Float> = floatPreferencesKey("${prefix}X")
    val y: Preferences.Key<Float> = floatPreferencesKey("${prefix}Y")
    val width: Preferences.Key<Float> = floatPreferencesKey("${prefix}Width")
    val height: Preferences.Key<Float> = floatPreferencesKey("${prefix}Height")

    companion object {
        const val FILE_NAME = "overlay_window"

        private val portrait = OverlayBoundsKeys("overlayPortrait")
        private val landscape = OverlayBoundsKeys("overlayLandscape")

        fun of(orientation: ScreenOrientation): OverlayBoundsKeys = when (orientation) {
            ScreenOrientation.Portrait -> portrait
            ScreenOrientation.Landscape -> landscape
        }
    }
}
