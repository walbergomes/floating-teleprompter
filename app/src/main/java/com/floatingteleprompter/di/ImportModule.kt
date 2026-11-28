package com.floatingteleprompter.di

import com.floatingteleprompter.importing.AndroidScriptImporter
import com.floatingteleprompter.importing.ScriptImporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ImportModule {

    @Binds
    abstract fun bindScriptImporter(impl: AndroidScriptImporter): ScriptImporter
}
