package com.floatingteleprompter.testing

import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.Script
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [ScriptRepository] mirroring the Room implementation's ordering and timestamp rules. */
class FakeScriptRepository(initialScripts: List<Script> = emptyList()) : ScriptRepository {

    private val scripts = MutableStateFlow(initialScripts)
    private var nextId = (initialScripts.maxOfOrNull { it.id } ?: 0L) + 1

    /** Timestamp used for created/updated scripts. */
    var now: Long = 1_000L

    val currentScripts: List<Script> get() = scripts.value

    override fun observeScripts(): Flow<List<Script>> = scripts.map { list ->
        list.sortedWith(compareByDescending<Script> { it.updatedAt }.thenByDescending { it.id })
    }

    override suspend fun getScript(id: Long): Script? = scripts.value.find { it.id == id }

    override suspend fun createScript(title: String, content: String): Long {
        val id = nextId++
        scripts.update { it + Script(id, title, content, createdAt = now, updatedAt = now) }
        return id
    }

    override suspend fun updateScript(id: Long, title: String, content: String) {
        scripts.update { list ->
            list.map { if (it.id == id) it.copy(title = title, content = content, updatedAt = now) else it }
        }
    }

    override suspend fun deleteScript(id: Long) {
        scripts.update { list -> list.filterNot { it.id == id } }
    }
}
