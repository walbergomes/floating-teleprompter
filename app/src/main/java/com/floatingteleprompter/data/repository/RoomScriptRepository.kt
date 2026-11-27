package com.floatingteleprompter.data.repository

import com.floatingteleprompter.data.db.ScriptDao
import com.floatingteleprompter.data.db.ScriptEntity
import com.floatingteleprompter.data.db.toDomain
import com.floatingteleprompter.domain.model.Script
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomScriptRepository @Inject constructor(
    private val dao: ScriptDao,
    private val clock: Clock,
) : ScriptRepository {

    override fun observeScripts(): Flow<List<Script>> =
        dao.observeAll().map { entities -> entities.map(ScriptEntity::toDomain) }

    override suspend fun getScript(id: Long): Script? = dao.getById(id)?.toDomain()

    override suspend fun createScript(title: String, content: String): Long {
        val now = clock.millis()
        return dao.insert(
            ScriptEntity(title = title, content = content, createdAt = now, updatedAt = now),
        )
    }

    override suspend fun updateScript(id: Long, title: String, content: String) {
        dao.update(id = id, title = title, content = content, updatedAt = clock.millis())
    }

    override suspend fun deleteScript(id: Long) {
        dao.deleteById(id)
    }
}
