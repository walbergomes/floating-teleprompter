package com.floatingteleprompter.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.floatingteleprompter.data.prefs.OverlayBoundsKeys
import com.floatingteleprompter.data.prefs.ReadingPreferencesKeys
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    // DataStore allows only one active instance per file, hence @Singleton.
    @Provides
    @Singleton
    fun provideReadingPreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(ReadingPreferencesKeys.FILE_NAME) },
        )

    @Provides
    @Singleton
    @OverlayWindowDataStore
    fun provideOverlayWindowDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(OverlayBoundsKeys.FILE_NAME) },
        )
}
