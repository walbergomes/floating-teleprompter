package com.floatingteleprompter.data.repository

import com.floatingteleprompter.domain.model.Script
import kotlinx.coroutines.flow.Flow

interface ScriptRepository {

    /** All scripts, most recently edited first. Emits again on every change. */
    fun observeScripts(): Flow<List<Script>>

    suspend fun getScript(id: Long): Script?

    /** Creates a script and returns its id. */
    suspend fun createScript(title: String, content: String): Long

    /** Updates title and content and bumps updatedAt. No-op if [id] does not exist. */
    suspend fun updateScript(id: Long, title: String, content: String)

    suspend fun deleteScript(id: Long)
}
