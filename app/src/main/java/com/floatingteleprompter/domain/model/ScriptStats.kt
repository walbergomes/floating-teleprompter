package com.floatingteleprompter.domain.model

import kotlin.math.ceil

/** Word count and a rough speaking time for a script. */
object ScriptStats {

    /** Average speaking pace, used for estimates only (the real pace depends on the reader). */
    const val WORDS_PER_MINUTE = 150

    private val whitespace = Regex("\\s+")

    fun wordCount(text: String): Int {
        val trimmed = text.trim()
        return if (trimmed.isEmpty()) 0 else trimmed.split(whitespace).size
    }

    /** Estimated seconds to read [wordCount] words aloud; 0 for an empty script. */
    fun estimatedSeconds(wordCount: Int): Int =
        if (wordCount <= 0) 0 else ceil(wordCount * 60.0 / WORDS_PER_MINUTE).toInt()
}
