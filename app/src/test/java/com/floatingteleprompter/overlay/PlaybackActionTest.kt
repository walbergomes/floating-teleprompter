package com.floatingteleprompter.overlay

import com.floatingteleprompter.scroll.ScrollPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackActionTest {

    @Test
    fun notificationOffersPause_whileScrollingOrCountingDown() {
        assertEquals(PlaybackAction.Pause, PlaybackAction.of(ScrollPhase.Playing))
        assertEquals(PlaybackAction.Pause, PlaybackAction.of(ScrollPhase.CountingDown))
        assertEquals(PlaybackAction.Pause, PlaybackAction.of(ScrollPhase.Holding))
    }

    @Test
    fun notificationOffersResume_whenPausedMidScript() {
        assertEquals(PlaybackAction.Resume, PlaybackAction.of(ScrollPhase.Paused))
    }

    @Test
    fun notificationOffersStart_atTheTopOrAfterTheEnd() {
        assertEquals(PlaybackAction.Start, PlaybackAction.of(ScrollPhase.Ready))
        assertEquals(PlaybackAction.Start, PlaybackAction.of(ScrollPhase.Finished))
    }
}
