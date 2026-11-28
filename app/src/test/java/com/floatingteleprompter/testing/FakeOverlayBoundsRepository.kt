package com.floatingteleprompter.testing

import com.floatingteleprompter.data.repository.OverlayBoundsRepository
import com.floatingteleprompter.domain.model.OverlayBounds
import com.floatingteleprompter.domain.model.ScreenOrientation

class FakeOverlayBoundsRepository : OverlayBoundsRepository {

    val savedBounds = mutableMapOf<ScreenOrientation, OverlayBounds>()

    override suspend fun getBounds(orientation: ScreenOrientation): OverlayBounds? = savedBounds[orientation]

    override suspend fun saveBounds(orientation: ScreenOrientation, bounds: OverlayBounds) {
        savedBounds[orientation] = bounds
    }

    override suspend fun clearBounds() {
        savedBounds.clear()
    }
}
