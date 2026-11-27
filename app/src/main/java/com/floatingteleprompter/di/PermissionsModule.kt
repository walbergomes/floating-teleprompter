package com.floatingteleprompter.di

import com.floatingteleprompter.permissions.AndroidAppPermissions
import com.floatingteleprompter.permissions.AppPermissions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class PermissionsModule {

    @Binds
    abstract fun bindAppPermissions(impl: AndroidAppPermissions): AppPermissions
}
