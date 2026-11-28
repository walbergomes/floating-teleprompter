package com.floatingteleprompter.overlay

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Starts and stops the floating teleprompter; an interface so ViewModels can be tested without a real service. */
interface TeleprompterLauncher {
    fun start(scriptId: Long)

    /** Closes the floating window, if it is open. */
    fun stop()
}

class ServiceTeleprompterLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) : TeleprompterLauncher {

    override fun start(scriptId: Long) {
        ContextCompat.startForegroundService(context, TeleprompterService.startIntent(context, scriptId))
    }

    override fun stop() {
        context.stopService(Intent(context, TeleprompterService::class.java))
    }
}
