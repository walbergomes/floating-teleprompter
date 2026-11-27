package com.floatingteleprompter.overlay

import android.content.Context
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Starts the floating teleprompter; an interface so ViewModels can be tested without a real service. */
interface TeleprompterLauncher {
    fun start(scriptId: Long)
}

class ServiceTeleprompterLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) : TeleprompterLauncher {

    override fun start(scriptId: Long) {
        ContextCompat.startForegroundService(context, TeleprompterService.startIntent(context, scriptId))
    }
}
