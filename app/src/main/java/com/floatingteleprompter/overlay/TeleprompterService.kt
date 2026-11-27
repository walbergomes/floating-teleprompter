package com.floatingteleprompter.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the floating teleprompter window alive while the user records with another
 * app. Started with [startIntent] (the script id travels in the Intent; the text is read from the repository)
 * and stopped from the window, the notification or [stopIntent].
 */
@AndroidEntryPoint
class TeleprompterService : LifecycleService() {

    @Inject
    lateinit var scriptRepository: ScriptRepository

    @Inject
    lateinit var readingPreferencesRepository: ReadingPreferencesRepository

    private lateinit var overlayWindowManager: OverlayWindowManager
    private val overlayState = MutableStateFlow<OverlayUiState?>(null)
    private var scriptJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        overlayWindowManager = OverlayWindowManager(this)
        TeleprompterNotification.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Must happen promptly after startForegroundService(), before any asynchronous work.
        startForeground(scriptTitle = overlayState.value?.scriptTitle)
        val scriptId = intent?.getLongExtra(EXTRA_SCRIPT_ID, NO_SCRIPT_ID) ?: NO_SCRIPT_ID
        if (scriptId == NO_SCRIPT_ID) stopSelf() else showScript(scriptId)
        // Without the Intent there is no script to show, so never restart automatically.
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayWindowManager.updateLayout()
    }

    override fun onDestroy() {
        overlayWindowManager.remove()
        super.onDestroy()
    }

    /** Starting again while running just swaps the script shown in the same window. */
    private fun showScript(scriptId: Long) {
        scriptJob?.cancel()
        scriptJob = lifecycleScope.launch {
            val script = scriptRepository.getScript(scriptId)
            if (script == null) {
                stopSelf()
                return@launch
            }
            startForeground(scriptTitle = script.title)
            readingPreferencesRepository.readingPreferences.collect { preferences ->
                overlayState.value = OverlayUiState(script.title, script.content, preferences)
                // Shown only once there is content, so an empty window never blocks touches.
                if (!overlayWindowManager.isShowing && !overlayWindowManager.show { OverlayRoot() }) {
                    stopSelf()
                }
            }
        }
    }

    @Composable
    private fun OverlayRoot() {
        val state = overlayState.collectAsStateWithLifecycle().value ?: return
        TeleprompterTheme(darkTheme = true, dynamicColor = false) {
            OverlayContent(state = state, onClose = ::stopSelf)
        }
    }

    private fun startForeground(scriptTitle: String?) {
        ServiceCompat.startForeground(
            this,
            TeleprompterNotification.NOTIFICATION_ID,
            TeleprompterNotification.build(this, scriptTitle),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
    }

    companion object {
        private const val ACTION_STOP = "com.floatingteleprompter.action.STOP_TELEPROMPTER"
        private const val EXTRA_SCRIPT_ID = "scriptId"
        private const val NO_SCRIPT_ID = -1L

        fun startIntent(context: Context, scriptId: Long): Intent =
            Intent(context, TeleprompterService::class.java).putExtra(EXTRA_SCRIPT_ID, scriptId)

        fun stopIntent(context: Context): Intent =
            Intent(context, TeleprompterService::class.java).setAction(ACTION_STOP)
    }
}
