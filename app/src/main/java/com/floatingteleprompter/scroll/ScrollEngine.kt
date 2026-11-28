package com.floatingteleprompter.scroll

import com.floatingteleprompter.domain.model.ReadingPreferences
import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ScrollPhase {
    /** At the top, waiting for play (initial state and after a restart). */
    Ready,

    /** Counting down before scrolling from the top; see [ScrollState.countdownSecondsLeft]. */
    CountingDown,
    Playing,

    /** Stopped on a timed pause marker; resumes by itself, see [ScrollState.holdSecondsLeft]. */
    Holding,
    Paused,

    /** Reached the end of the text. */
    Finished,
}

/**
 * @property offsetDp how far the text has scrolled, in dp (the UI converts it to pixels).
 * @property countdownSecondsLeft whole seconds left (3, 2, 1) while [phase] is [ScrollPhase.CountingDown], else 0.
 * @property progress how much of the text has scrolled by, from 0 to 1.
 * @property holdSecondsLeft whole seconds left while [phase] is [ScrollPhase.Holding], else 0.
 */
data class ScrollState(
    val phase: ScrollPhase,
    val offsetDp: Float,
    val speedDpPerSecond: Float,
    val countdownSecondsLeft: Int = 0,
    val progress: Float = 0f,
    val holdSecondsLeft: Int = 0,
) {
    /** Whether the UI must keep feeding frames to [ScrollEngine.onFrame]. */
    val needsFrames: Boolean
        get() = phase == ScrollPhase.Playing || phase == ScrollPhase.CountingDown || phase == ScrollPhase.Holding
}

/**
 * Where scrolling stops for a pause marker: the offset at which the marker's line reaches the reading line.
 * [seconds] null waits for play; otherwise scrolling resumes by itself after that time.
 */
data class PausePoint(val offsetDp: Float, val seconds: Int?)

/**
 * Teleprompter scrolling logic, independent of any UI.
 *
 * The position advances by real elapsed time between frames (speed × frame delta), never by fixed steps, so
 * the scroll looks the same at 60, 90 or 120 Hz. The UI calls [onFrame] with each frame's timestamp
 * (e.g. from `withFrameNanos`) while [ScrollState.needsFrames] is true.
 *
 * Starting from the top runs an optional countdown first; resuming from a pause does not.
 *
 * Not thread-safe: call it from the main thread only.
 */
class ScrollEngine(
    speedDpPerSecond: Float,
    countdownSeconds: Int = 0,
) {

    private var phase = ScrollPhase.Ready
    private var speed = speedDpPerSecond.coerceIn(SPEED_RANGE)
    private var countdownSeconds = countdownSeconds.coerceIn(COUNTDOWN_RANGE)
    private var countdownRemainingNanos = 0L
    private var holdRemainingNanos = 0L
    private var pausePoints: List<PausePoint> = emptyList()

    // Double accumulator: adding tiny per-frame increments to a large Float would drift over a long script.
    private var offset = 0.0
    private var maxOffset: Double? = null
    private var lastFrameNanos: Long? = null

    private val isRunning: Boolean
        get() = phase == ScrollPhase.Playing || phase == ScrollPhase.CountingDown || phase == ScrollPhase.Holding

    private val _state = MutableStateFlow(currentState())
    val state: StateFlow<ScrollState> = _state.asStateFlow()

    fun play() {
        when (phase) {
            ScrollPhase.Playing, ScrollPhase.CountingDown, ScrollPhase.Holding -> return
            ScrollPhase.Paused -> phase = ScrollPhase.Playing
            ScrollPhase.Ready, ScrollPhase.Finished -> {
                offset = 0.0
                startFromTop()
            }
        }
        // The first frame after (re)starting only records the time, so the paused time isn't scrolled over.
        lastFrameNanos = null
        publish()
    }

    /** Pausing during the countdown cancels it: the text stays at the top, ready to start again. */
    fun pause() {
        phase = when (phase) {
            ScrollPhase.Playing, ScrollPhase.Holding -> ScrollPhase.Paused
            ScrollPhase.CountingDown -> ScrollPhase.Ready
            else -> return
        }
        lastFrameNanos = null
        publish()
    }

    fun togglePlayPause() {
        if (isRunning) pause() else play()
    }

    /** Goes back to the top and waits for play. */
    fun restart() {
        offset = 0.0
        phase = ScrollPhase.Ready
        lastFrameNanos = null
        publish()
    }

    /** Takes effect immediately, even mid-scroll. Clamped to the allowed range. */
    fun setSpeed(dpPerSecond: Float) {
        speed = dpPerSecond.coerceIn(SPEED_RANGE)
        publish()
    }

    fun increaseSpeed() = setSpeed(speed + SPEED_STEP_DP_PER_SECOND)

    fun decreaseSpeed() = setSpeed(speed - SPEED_STEP_DP_PER_SECOND)

    /** Used the next time scrolling starts from the top; 0 disables the countdown. */
    fun setCountdownSeconds(seconds: Int) {
        countdownSeconds = seconds.coerceIn(COUNTDOWN_RANGE)
    }

    /**
     * Pause markers, measured by the UI from the text layout. Scrolling stops when it reaches one; resuming
     * goes on from there without stopping again, and a restart re-arms them all.
     */
    fun setPausePoints(points: List<PausePoint>) {
        pausePoints = points.sortedBy { it.offsetDp }
    }

    /**
     * How far the text can scroll (content height minus viewport height), measured by the UI. Must be
     * updated whenever the text, font size or window size changes.
     */
    fun setMaxOffset(maxOffsetDp: Float) {
        val max = maxOffsetDp.coerceAtLeast(0f).toDouble()
        maxOffset = max
        if (offset > max) offset = max
        when {
            phase == ScrollPhase.Playing && offset >= max -> finish()
            // The content grew after the end was reached (bigger font, smaller window): allow resuming.
            phase == ScrollPhase.Finished && offset < max -> phase = ScrollPhase.Paused
        }
        publish()
    }

    fun onFrame(frameTimeNanos: Long) {
        if (!isRunning) {
            lastFrameNanos = null
            return
        }
        val last = lastFrameNanos
        lastFrameNanos = frameTimeNanos
        if (last == null) return

        // A long gap (window hidden, system hiccup) must not make the text jump ahead.
        val deltaNanos = (frameTimeNanos - last).coerceIn(0L, MAX_FRAME_DELTA_NANOS)
        when (phase) {
            ScrollPhase.CountingDown -> {
                countdownRemainingNanos -= deltaNanos
                if (countdownRemainingNanos <= 0) phase = ScrollPhase.Playing
            }
            ScrollPhase.Holding -> {
                holdRemainingNanos -= deltaNanos
                if (holdRemainingNanos <= 0) phase = ScrollPhase.Playing
            }
            else -> advance(deltaNanos)
        }
        publish()
    }

    private fun advance(deltaNanos: Long) {
        val previous = offset
        offset += speed.toDouble() * deltaNanos / NANOS_PER_SECOND
        // Strictly after the previous offset: resuming from a pause point does not stop on it again.
        val reached = pausePoints.firstOrNull { it.offsetDp > previous && it.offsetDp <= offset }
        if (reached != null) {
            offset = reached.offsetDp.toDouble()
            if (reached.seconds == null) {
                phase = ScrollPhase.Paused
                lastFrameNanos = null
            } else {
                phase = ScrollPhase.Holding
                holdRemainingNanos = reached.seconds * NANOS_PER_SECOND.toLong()
            }
            return
        }
        maxOffset?.let { max -> if (offset >= max) finish() }
    }

    private fun startFromTop() {
        if (countdownSeconds > 0) {
            countdownRemainingNanos = countdownSeconds * NANOS_PER_SECOND.toLong()
            phase = ScrollPhase.CountingDown
        } else {
            phase = ScrollPhase.Playing
        }
    }

    private fun finish() {
        offset = maxOffset ?: offset
        phase = ScrollPhase.Finished
        lastFrameNanos = null
    }

    private fun publish() {
        _state.value = currentState()
    }

    private fun currentState() = ScrollState(
        phase = phase,
        offsetDp = offset.toFloat(),
        speedDpPerSecond = speed,
        countdownSecondsLeft = if (phase == ScrollPhase.CountingDown) {
            ceil(countdownRemainingNanos / NANOS_PER_SECOND).toInt()
        } else {
            0
        },
        progress = maxOffset?.takeIf { it > 0 }?.let { (offset / it).toFloat().coerceIn(0f, 1f) }
            ?: if (phase == ScrollPhase.Finished) 1f else 0f,
        holdSecondsLeft = if (phase == ScrollPhase.Holding) ceil(holdRemainingNanos / NANOS_PER_SECOND).toInt() else 0,
    )

    companion object {
        val SPEED_RANGE = ReadingPreferences.SCROLL_SPEED_DP_PER_SECOND_RANGE
        /** 0.1× of the default speed. */
        const val SPEED_STEP_DP_PER_SECOND = 3f
        val COUNTDOWN_RANGE = ReadingPreferences.COUNTDOWN_SECONDS_RANGE
        internal const val MAX_FRAME_DELTA_NANOS = 100_000_000L // 100 ms
        private const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
