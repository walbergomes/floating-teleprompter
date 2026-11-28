package com.floatingteleprompter.domain.model

/**
 * Orientation of the full-screen teleprompter. Lying flat under a teleprompter glass, the phone can't tell
 * which side is up, so automatic rotation would flip the text at random: the user can lock it.
 */
enum class FullScreenOrientation {
    /** Follows the phone's auto-rotate setting. */
    Auto,
    Portrait,
    Landscape,
}
