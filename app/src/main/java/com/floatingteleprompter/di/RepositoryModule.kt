package com.floatingteleprompter.di

import com.floatingteleprompter.data.repository.RoomScriptRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindScriptRepository(impl: RoomScriptRepository): ScriptRepository
}
