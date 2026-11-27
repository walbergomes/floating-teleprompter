package com.floatingteleprompter.di

import android.content.Context
import androidx.room.Room
import com.floatingteleprompter.data.db.ScriptDao
import com.floatingteleprompter.data.db.TeleprompterDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TeleprompterDatabase =
        Room.databaseBuilder(context, TeleprompterDatabase::class.java, TeleprompterDatabase.NAME)
            .build()

    @Provides
    fun provideScriptDao(database: TeleprompterDatabase): ScriptDao = database.scriptDao()
}
