package com.floatingteleprompter.domain.model

/** `[pausa]` (waits for a tap, [seconds] null) or `[pausa 3s]`, at [start, end) in the script text. */
data class PauseMarker(val start: Int, val end: Int, val seconds: Int?)

/** Any other `[text]`: a reminder for the reader, not to be read aloud. */
data class ReminderMarker(val start: Int, val end: Int)

/**
 * The bracketed markers of a script. The text itself is kept as typed (markers stay visible, just styled), so
 * marker positions are offsets into [text].
 */
data class ScriptMarkup(
    val text: String,
    val pauses: List<PauseMarker> = emptyList(),
    val reminders: List<ReminderMarker> = emptyList(),
) {
    /** Words read aloud: everything outside the brackets. */
    val spokenWordCount: Int
        get() = ScriptStats.wordCount(bracketed.replace(text, " "))

    /** Speaking time plus the timed pauses. */
    val estimatedSeconds: Int
        get() = ScriptStats.estimatedSeconds(spokenWordCount) + pauses.sumOf { it.seconds ?: 0 }

    companion object {
        const val MAX_PAUSE_SECONDS = 60

        private val bracketed = Regex("""\[([^\[\]\n]{1,200})]""")
        private val pause = Regex("""^\s*pausa(?:\s+(\d{1,3})\s*s?)?\s*$""", RegexOption.IGNORE_CASE)

        fun parse(text: String): ScriptMarkup {
            val pauses = mutableListOf<PauseMarker>()
            val reminders = mutableListOf<ReminderMarker>()
            bracketed.findAll(text).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                val pauseMatch = pause.matchEntire(match.groupValues[1])
                if (pauseMatch == null) {
                    reminders += ReminderMarker(start, end)
                } else {
                    val seconds = pauseMatch.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
                    pauses += PauseMarker(start, end, seconds?.coerceAtMost(MAX_PAUSE_SECONDS))
                }
            }
            return ScriptMarkup(text, pauses, reminders)
        }
    }
}
