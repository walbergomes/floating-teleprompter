package com.floatingteleprompter.domain.model

/**
 * A teleprompter script written by the user.
 *
 * @property createdAt epoch millis when the script was created.
 * @property updatedAt epoch millis of the last edit; equals [createdAt] until the first edit.
 */
data class Script(
    val id: Long,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)
