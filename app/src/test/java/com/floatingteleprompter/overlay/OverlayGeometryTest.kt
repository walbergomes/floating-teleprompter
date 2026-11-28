package com.floatingteleprompter.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayGeometryTest {

    // A 1080 x 2340 portrait screen with a 100 px status bar/cutout on top and a 60 px navigation bar.
    private val safeArea = WindowRect(x = 0f, y = 100f, width = 1080f, height = 2180f)
    private val geometry = OverlayGeometry(minWidth = 800f, minHeight = 260f)

    @Test
    fun defaultRect_isAFullWidthStripRightBelowTheCamera() {
        assertEquals(WindowRect(0f, 100f, 1080f, 525f), geometry.defaultRect(safeArea, defaultHeight = 525f))
    }

    @Test
    fun move_followsTheFinger() {
        val rect = WindowRect(100f, 300f, 800f, 400f)

        assertEquals(WindowRect(150f, 280f, 800f, 400f), geometry.move(rect, dx = 50f, dy = -20f, safeArea))
    }

    @Test
    fun move_stopsAtTheEdgesOfTheSafeArea() {
        val rect = WindowRect(100f, 300f, 800f, 400f)

        // Up into the status bar / camera cutout and past the left edge.
        assertEquals(WindowRect(0f, 100f, 800f, 400f), geometry.move(rect, dx = -500f, dy = -900f, safeArea))
        // Past the right edge and into the navigation bar.
        assertEquals(WindowRect(280f, 1880f, 800f, 400f), geometry.move(rect, dx = 900f, dy = 5000f, safeArea))
    }

    @Test
    fun resizeCentered_growsBothSidesAndTheBottom_keepingTheCenterAndTheTop() {
        val rect = WindowRect(140f, 300f, 800f, 400f) // centered: 140 + 400 = 540

        assertEquals(WindowRect(90f, 300f, 900f, 500f), geometry.resizeCentered(rect, 100f, 100f, safeArea))
    }

    @Test
    fun resizeCentered_stopsAtTheSafeAreaAndAtTheMinimumSize() {
        val rect = WindowRect(140f, 300f, 800f, 400f)

        assertEquals(WindowRect(0f, 300f, 1080f, 1980f), geometry.resizeCentered(rect, 5000f, 5000f, safeArea))
        assertEquals(WindowRect(140f, 300f, 800f, 260f), geometry.resizeCentered(rect, -5000f, -5000f, safeArea))
    }

    @Test
    fun resizeCentered_offCenterWindow_cannotGrowPastTheNearestEdge() {
        // Center at 300: only 300 px to the left edge, so at most 600 px wide.
        val rect = WindowRect(0f, 300f, 600f, 400f).copy(x = 0f)

        assertEquals(WindowRect(0f, 300f, 600f, 400f), geometry.resizeCentered(rect, 400f, 0f, safeArea))
    }

    @Test
    fun fit_shrinksAndMovesBoundsSavedForABiggerArea() {
        // e.g. saved before the display zoom changed
        val saved = WindowRect(500f, 2000f, 1500f, 600f)

        assertEquals(WindowRect(0f, 1680f, 1080f, 600f), geometry.fit(saved, safeArea))
    }

    @Test
    fun anAreaSmallerThanTheMinimumSize_winsOverTheMinimum() {
        val tinyArea = WindowRect(0f, 0f, 600f, 200f)

        assertEquals(WindowRect(0f, 0f, 600f, 200f), geometry.fit(WindowRect(50f, 50f, 300f, 100f), tinyArea))
    }
}
