package com.floatingteleprompter.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /** Injected instead of calling System.currentTimeMillis() so timestamps are testable. */
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
