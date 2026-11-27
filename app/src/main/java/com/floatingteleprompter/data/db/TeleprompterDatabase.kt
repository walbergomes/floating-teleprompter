package com.floatingteleprompter.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ScriptEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class TeleprompterDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao

    companion object {
        const val NAME = "teleprompter.db"
    }
}
