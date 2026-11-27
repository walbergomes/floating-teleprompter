package com.floatingteleprompter.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScriptDao {

    /** Most recently edited first; id breaks ties so the order is stable. */
    @Query("SELECT * FROM scripts ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<ScriptEntity>>

    @Query("SELECT * FROM scripts WHERE id = :id")
    suspend fun getById(id: Long): ScriptEntity?

    @Insert
    suspend fun insert(script: ScriptEntity): Long

    /** Updates only the editable fields, so createdAt is never touched. Returns rows updated. */
    @Query("UPDATE scripts SET title = :title, content = :content, updatedAt = :updatedAt WHERE id = :id")
    suspend fun update(id: Long, title: String, content: String, updatedAt: Long): Int

    @Query("DELETE FROM scripts WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
