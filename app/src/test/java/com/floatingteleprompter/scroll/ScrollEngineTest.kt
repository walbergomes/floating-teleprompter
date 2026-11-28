package com.floatingteleprompter.scroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollEngineTest {

    private var clockNanos = 0L

    private fun ScrollEngine.offset() = state.value.offsetDp
    private fun ScrollEngine.phase() = state.value.phase

    /** Feeds frames at [hz] for [seconds] of simulated time, like withFrameNanos would. */
    private fun ScrollEngine.runFor(seconds: Double, hz: Int = 60) {
        val frameNanos = 1_000_000_000L / hz
        val end = clockNanos + (seconds * 1_000_000_000).toLong()
        onFrame(clockNanos)
        while (clockNanos < end) {
            clockNanos = minOf(clockNanos + frameNanos, end)
            onFrame(clockNanos)
        }
    }

    // Basics

    @Test
    fun startsReadyAtTheTop() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)

        assertEquals(ScrollPhase.Ready, engine.phase())
        assertEquals(0f, engine.offset())
        assertFalse(engine.state.value.needsFrames)
    }

    @Test
    fun framesAreIgnoredUntilPlay() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)

        engine.runFor(seconds = 2.0)

        assertEquals(0f, engine.offset())
    }

    @Test
    fun play_scrollsBySpeedTimesElapsedTime() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)

        engine.play()
        engine.runFor(seconds = 2.0)

        assertEquals(ScrollPhase.Playing, engine.phase())
        assertEquals(60f, engine.offset(), 0.01f)
    }

    @Test
    fun scrollDistance_isTheSameAt60_90And120Hz() {
        val offsets = listOf(60, 90, 120).map { hz ->
            clockNanos = 0L
            ScrollEngine(speedDpPerSecond = 40f).apply {
                play()
                runFor(seconds = 3.0, hz = hz)
            }.offset()
        }

        offsets.forEach { assertEquals(120f, it, 0.01f) }
    }

    @Test
    fun firstFrameAfterPlay_onlyRecordsTheTime() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        clockNanos = 50_000_000_000L // frames' clock is arbitrary (time since boot)

        engine.play()
        engine.onFrame(clockNanos)

        assertEquals(0f, engine.offset())
    }

    @Test
    fun longGapBetweenFrames_isCappedSoTheTextDoesNotJump() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()

        engine.onFrame(0L)
        engine.onFrame(5_000_000_000L) // 5 s without frames

        val cappedSeconds = ScrollEngine.MAX_FRAME_DELTA_NANOS / 1e9f
        assertEquals(30f * cappedSeconds, engine.offset(), 0.001f)
    }

    @Test
    fun framesGoingBackInTime_areIgnored() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()

        engine.onFrame(1_000_000_000L)
        engine.onFrame(500_000_000L)

        assertEquals(0f, engine.offset())
    }

    // Pause / resume / restart

    @Test
    fun pause_stopsScrolling_andResumeSkipsThePausedTime() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()
        engine.runFor(seconds = 1.0)

        engine.pause()
        clockNanos += 10_000_000_000L // 10 s paused
        engine.onFrame(clockNanos)
        assertEquals(ScrollPhase.Paused, engine.phase())
        assertEquals(30f, engine.offset(), 0.01f)

        engine.play()
        engine.runFor(seconds = 1.0)
        assertEquals(60f, engine.offset(), 0.01f)
    }

    @Test
    fun togglePlayPause_alternates() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)

        engine.togglePlayPause()
        assertEquals(ScrollPhase.Playing, engine.phase())

        engine.togglePlayPause()
        assertEquals(ScrollPhase.Paused, engine.phase())
    }

    @Test
    fun restart_goesBackToTheTopAndWaits() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()
        engine.runFor(seconds = 2.0)

        engine.restart()
        engine.runFor(seconds = 1.0)

        assertEquals(ScrollPhase.Ready, engine.phase())
        assertEquals(0f, engine.offset())
    }

    // Speed

    @Test
    fun speedChanges_applyImmediatelyMidScroll() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()
        engine.runFor(seconds = 1.0)

        engine.setSpeed(60f)
        engine.runFor(seconds = 1.0)

        assertEquals(90f, engine.offset(), 0.01f)
    }

    @Test
    fun increaseAndDecreaseSpeed_stepAndStayWithinRange() {
        val range = ScrollEngine.SPEED_RANGE
        val engine = ScrollEngine(speedDpPerSecond = 30f)

        engine.increaseSpeed()
        assertEquals(30f + ScrollEngine.SPEED_STEP_DP_PER_SECOND, engine.state.value.speedDpPerSecond)

        engine.setSpeed(range.endInclusive)
        engine.increaseSpeed()
        assertEquals(range.endInclusive, engine.state.value.speedDpPerSecond)

        engine.setSpeed(range.start)
        engine.decreaseSpeed()
        assertEquals(range.start, engine.state.value.speedDpPerSecond)
    }

    @Test
    fun initialSpeedOutOfRange_isClamped() {
        assertEquals(ScrollEngine.SPEED_RANGE.endInclusive, ScrollEngine(10_000f).state.value.speedDpPerSecond)
    }

    // Countdown

    @Test
    fun play_fromTheTop_countsDownBeforeScrolling() {
        val engine = ScrollEngine(speedDpPerSecond = 30f, countdownSeconds = 3)

        engine.play()
        assertEquals(ScrollPhase.CountingDown, engine.phase())
        assertEquals(3, engine.state.value.countdownSecondsLeft)
        assertTrue(engine.state.value.needsFrames)

        engine.runFor(seconds = 1.0)
        assertEquals(2, engine.state.value.countdownSecondsLeft)
        engine.runFor(seconds = 1.5)
        assertEquals(1, engine.state.value.countdownSecondsLeft)
        assertEquals(0f, engine.offset())

        engine.runFor(seconds = 0.5)
        assertEquals(ScrollPhase.Playing, engine.phase())
        assertEquals(0, engine.state.value.countdownSecondsLeft)

        engine.runFor(seconds = 1.0)
        assertEquals(30f, engine.offset(), 0.01f)
    }

    @Test
    fun resumingFromAPause_skipsTheCountdown() {
        val engine = ScrollEngine(speedDpPerSecond = 30f, countdownSeconds = 3)
        engine.play()
        engine.runFor(seconds = 4.0)

        engine.pause()
        engine.play()

        assertEquals(ScrollPhase.Playing, engine.phase())
    }

    @Test
    fun pausingDuringTheCountdown_cancelsItAndTheNextPlayStartsItOver() {
        val engine = ScrollEngine(speedDpPerSecond = 30f, countdownSeconds = 3)
        engine.play()
        engine.runFor(seconds = 2.0)

        engine.togglePlayPause()
        assertEquals(ScrollPhase.Ready, engine.phase())
        assertEquals(0, engine.state.value.countdownSecondsLeft)

        engine.play()
        assertEquals(3, engine.state.value.countdownSecondsLeft)
    }

    @Test
    fun restartingAfterTheEnd_countsDownAgain() {
        val engine = ScrollEngine(speedDpPerSecond = 30f, countdownSeconds = 2)
        engine.setMaxOffset(30f)
        engine.play()
        engine.runFor(seconds = 4.0)
        assertEquals(ScrollPhase.Finished, engine.phase())

        engine.play()

        assertEquals(ScrollPhase.CountingDown, engine.phase())
        assertEquals(0f, engine.offset())
    }

    @Test
    fun setCountdownSeconds_appliesToTheNextStartAndIsClamped() {
        val engine = ScrollEngine(speedDpPerSecond = 30f, countdownSeconds = 3)

        engine.setCountdownSeconds(0)
        engine.play()
        assertEquals(ScrollPhase.Playing, engine.phase())

        engine.restart()
        engine.setCountdownSeconds(99)
        engine.play()
        assertEquals(ScrollEngine.COUNTDOWN_RANGE.last, engine.state.value.countdownSecondsLeft)
    }

    // Pause markers

    @Test
    fun pauseMarker_stopsExactlyThere_andWaitsForPlay() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(1_000f)
        engine.setPausePoints(listOf(PausePoint(offsetDp = 45f, seconds = null)))
        engine.play()

        engine.runFor(seconds = 3.0)
        assertEquals(ScrollPhase.Paused, engine.phase())
        assertEquals(45f, engine.offset())

        engine.play()
        engine.runFor(seconds = 1.0)
        assertEquals(ScrollPhase.Playing, engine.phase()) // does not stop on the same marker again
        assertEquals(75f, engine.offset(), 0.01f)
    }

    @Test
    fun timedPauseMarker_holdsThenResumesByItself() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(1_000f)
        engine.setPausePoints(listOf(PausePoint(offsetDp = 30f, seconds = 2)))
        engine.play()

        engine.runFor(seconds = 1.5)
        assertEquals(ScrollPhase.Holding, engine.phase())
        assertEquals(30f, engine.offset())
        assertTrue(engine.state.value.needsFrames)

        engine.runFor(seconds = 1.0)
        assertEquals(1, engine.state.value.holdSecondsLeft)
        engine.runFor(seconds = 1.0)
        assertEquals(ScrollPhase.Playing, engine.phase())

        // Held from t=1.0 to t=3.0, then 1.5 s more of scrolling: 30 + 1.5 × 30.
        engine.runFor(seconds = 1.0)
        assertEquals(75f, engine.offset(), 1f)
    }

    @Test
    fun pausingDuringAHold_skipsTheRestOfIt() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(1_000f)
        engine.setPausePoints(listOf(PausePoint(offsetDp = 30f, seconds = 10)))
        engine.play()
        engine.runFor(seconds = 1.5)

        engine.togglePlayPause()
        assertEquals(ScrollPhase.Paused, engine.phase())
        engine.togglePlayPause()
        assertEquals(ScrollPhase.Playing, engine.phase())
    }

    @Test
    fun restart_rearmsThePauseMarkers() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(1_000f)
        engine.setPausePoints(listOf(PausePoint(offsetDp = 30f, seconds = null)))
        engine.play()
        engine.runFor(seconds = 2.0)
        engine.play()
        engine.runFor(seconds = 1.0)

        engine.restart()
        engine.play()
        engine.runFor(seconds = 2.0)

        assertEquals(ScrollPhase.Paused, engine.phase())
        assertEquals(30f, engine.offset())
    }

    // Progress

    @Test
    fun progress_goesFromZeroToOneAlongTheText() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(60f)
        assertEquals(0f, engine.state.value.progress)

        engine.play()
        engine.runFor(seconds = 1.0)
        assertEquals(0.5f, engine.state.value.progress, 0.01f)

        engine.runFor(seconds = 2.0)
        assertEquals(1f, engine.state.value.progress)
    }

    @Test
    fun progress_isZeroUntilTheTextIsMeasured() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.play()
        engine.runFor(seconds = 1.0)

        assertEquals(0f, engine.state.value.progress)
    }

    // End of the text

    @Test
    fun reachingTheEnd_finishesExactlyAtTheLimit() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(45f)
        engine.play()

        engine.runFor(seconds = 3.0)

        assertEquals(ScrollPhase.Finished, engine.phase())
        assertEquals(45f, engine.offset())
        assertFalse(engine.state.value.needsFrames)
    }

    @Test
    fun play_afterFinishing_startsAgainFromTheTop() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(30f)
        engine.play()
        engine.runFor(seconds = 2.0)

        engine.play()

        assertEquals(ScrollPhase.Playing, engine.phase())
        assertEquals(0f, engine.offset())
    }

    @Test
    fun textThatFitsTheWindow_finishesOnTheFirstFrame() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(0f)
        engine.play()

        engine.runFor(seconds = 0.1)

        assertEquals(ScrollPhase.Finished, engine.phase())
        assertEquals(0f, engine.offset())
    }

    @Test
    fun shrinkingTheLimitBelowTheOffset_clampsAndFinishes() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(1_000f)
        engine.play()
        engine.runFor(seconds = 2.0)

        engine.setMaxOffset(20f) // e.g. the font got smaller

        assertEquals(20f, engine.offset())
        assertEquals(ScrollPhase.Finished, engine.phase())
    }

    @Test
    fun growingTheLimitAfterFinishing_allowsResumingFromThere() {
        val engine = ScrollEngine(speedDpPerSecond = 30f)
        engine.setMaxOffset(30f)
        engine.play()
        engine.runFor(seconds = 2.0)

        engine.setMaxOffset(300f) // e.g. the font got bigger
        assertEquals(ScrollPhase.Paused, engine.phase())

        engine.play()
        engine.runFor(seconds = 1.0)
        assertEquals(60f, engine.offset(), 0.01f)
        assertTrue(engine.state.value.needsFrames)
    }
}
