package com.floatingteleprompter.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.floatingteleprompter.domain.model.Script

@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)

fun ScriptEntity.toDomain(): Script = Script(
    id = id,
    title = title,
    content = content,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
