package com.floatingteleprompter.di

import com.floatingteleprompter.overlay.ServiceTeleprompterLauncher
import com.floatingteleprompter.overlay.TeleprompterLauncher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class OverlayModule {

    @Binds
    abstract fun bindTeleprompterLauncher(impl: ServiceTeleprompterLauncher): TeleprompterLauncher
}
