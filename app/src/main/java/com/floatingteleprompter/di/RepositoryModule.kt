package com.floatingteleprompter.di

import com.floatingteleprompter.data.repository.DataStoreOverlayBoundsRepository
import com.floatingteleprompter.data.repository.DataStoreReadingPreferencesRepository
import com.floatingteleprompter.data.repository.OverlayBoundsRepository
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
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

    @Binds
    abstract fun bindReadingPreferencesRepository(
        impl: DataStoreReadingPreferencesRepository,
    ): ReadingPreferencesRepository

    @Binds
    abstract fun bindOverlayBoundsRepository(impl: DataStoreOverlayBoundsRepository): OverlayBoundsRepository
}
