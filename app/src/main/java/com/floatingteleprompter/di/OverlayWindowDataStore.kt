package com.floatingteleprompter.di

import javax.inject.Qualifier

/** The DataStore holding the floating window's position and size (separate from the reading preferences). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OverlayWindowDataStore
