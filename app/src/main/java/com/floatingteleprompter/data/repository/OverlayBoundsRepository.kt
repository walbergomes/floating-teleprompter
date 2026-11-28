package com.floatingteleprompter.data.repository

import com.floatingteleprompter.domain.model.OverlayBounds
import com.floatingteleprompter.domain.model.ScreenOrientation

/** Where the user left the floating window, remembered separately for portrait and landscape. */
interface OverlayBoundsRepository {

    /** Null until the user moves or resizes the window in this orientation. */
    suspend fun getBounds(orientation: ScreenOrientation): OverlayBounds?

    suspend fun saveBounds(orientation: ScreenOrientation, bounds: OverlayBounds)

    /** Forgets both orientations, so the window opens at its default place again. */
    suspend fun clearBounds()
}
