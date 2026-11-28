package com.floatingteleprompter.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.floatingteleprompter.data.repository.OverlayBoundsRepository
import com.floatingteleprompter.data.repository.ReadingPreferencesRepository
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.TeleprompterMode
import com.floatingteleprompter.teleprompter.TeleprompterSession
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the floating teleprompter window alive while the user records with another
 * app. Started with [startIntent] (the script id travels in the Intent; the text is read from the repository)
 * and stopped from the window, the notification or [stopIntent].
 *
 * Android glue only; what is shown and how it scrolls lives in [TeleprompterSession].
 */
@AndroidEntryPoint
class TeleprompterService : LifecycleService() {

    @Inject
    lateinit var scriptRepository: ScriptRepository

    @Inject
    lateinit var readingPreferencesRepository: ReadingPreferencesRepository

    @Inject
    lateinit var overlayBoundsRepository: OverlayBoundsRepository

    private lateinit var overlayWindowManager: OverlayWindowManager
    private lateinit var session: TeleprompterSession
    private var loadJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        overlayWindowManager = OverlayWindowManager(this)
        session = TeleprompterSession(
            scriptRepository,
            readingPreferencesRepository,
            lifecycleScope,
            TeleprompterMode.FloatingWindow,
        )
        TeleprompterNotification.createChannel(this)
        keepNotificationInSync()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                // A stale notification action can't revive a teleprompter that is no longer on screen.
                if (overlayWindowManager.isShowing) session.togglePlayPause() else stopSelf()
                return START_NOT_STICKY
            }
        }
        // Must happen promptly after startForegroundService(), before any asynchronous work.
        startForeground(
            scriptTitle = session.content.value?.scriptTitle,
            playbackAction = PlaybackAction.of(session.scrollState.value.phase),
        )
        val scriptId = intent?.getLongExtra(EXTRA_SCRIPT_ID, NO_SCRIPT_ID) ?: NO_SCRIPT_ID
        if (scriptId == NO_SCRIPT_ID) stopSelf() else showScript(scriptId)
        // Without the Intent there is no script to show, so never restart automatically.
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!overlayWindowManager.isShowing) return
        // Portrait and landscape remember their own position; also re-fits after display size changes.
        val orientation = overlayWindowManager.orientation
        lifecycleScope.launch {
            overlayWindowManager.setBounds(overlayBoundsRepository.getBounds(orientation))
        }
    }

    override fun onDestroy() {
        overlayWindowManager.remove()
        super.onDestroy()
    }

    /** Starting again while running just swaps the script shown in the same window. */
    private fun showScript(scriptId: Long) {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            if (!session.load(scriptId)) {
                stopSelf()
                return@launch
            }
            if (overlayWindowManager.isShowing) return@launch
            val bounds = overlayBoundsRepository.getBounds(overlayWindowManager.orientation)
            // Shown only once there is content, so an empty window never blocks touches.
            if (!overlayWindowManager.show(bounds) { OverlayRoot() }) stopSelf()
        }
    }

    /** Updates the notification when the script or the play/pause action changes (not on every frame). */
    private fun keepNotificationInSync() {
        lifecycleScope.launch {
            combine(
                session.content.map { it?.scriptTitle },
                session.scrollState.map { PlaybackAction.of(it.phase) },
            ) { title, action -> title to action }
                .distinctUntilChanged()
                .collect { (title, action) ->
                    if (title != null) startForeground(scriptTitle = title, playbackAction = action)
                }
        }
    }

    @Composable
    private fun OverlayRoot() {
        val content = session.content.collectAsStateWithLifecycle().value ?: return
        val scrollState = session.scrollState.collectAsStateWithLifecycle()
        // Same Material You colors as the app.
        TeleprompterTheme {
            OverlayContent(
                state = content,
                scrollState = scrollState,
                onFrame = session::onFrame,
                onMaxOffsetChange = session::setMaxOffset,
                onPausePointsChange = session::setPausePoints,
                onTogglePlayPause = session::togglePlayPause,
                onRestart = session::restart,
                onSpeedDown = session::decreaseSpeed,
                onSpeedUp = session::increaseSpeed,
                onClose = ::stopSelf,
                windowActions = remember {
                    OverlayWindowActions(
                        // Nothing scrolls away while the user is busy adjusting the window.
                        onAdjustStart = session::pause,
                        onMove = overlayWindowManager::moveBy,
                        onResize = overlayWindowManager::resizeCenteredBy,
                        onSave = ::saveWindowBounds,
                        onRestore = {
                            overlayWindowManager.setBounds(null)
                            saveWindowBounds()
                        },
                    )
                },
            )
        }
    }

    /** Saved when a handle of the adjust mode is released and on "Pronto", not on every move. */
    private fun saveWindowBounds() {
        val orientation = overlayWindowManager.orientation
        val bounds = overlayWindowManager.currentBounds()
        lifecycleScope.launch { overlayBoundsRepository.saveBounds(orientation, bounds) }
    }

    private fun startForeground(scriptTitle: String?, playbackAction: PlaybackAction) {
        ServiceCompat.startForeground(
            this,
            TeleprompterNotification.NOTIFICATION_ID,
            TeleprompterNotification.build(this, scriptTitle, playbackAction),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
    }

    companion object {
        private const val ACTION_STOP = "com.floatingteleprompter.action.STOP_TELEPROMPTER"
        private const val ACTION_TOGGLE_PLAY_PAUSE = "com.floatingteleprompter.action.TOGGLE_PLAY_PAUSE"
        private const val EXTRA_SCRIPT_ID = "scriptId"
        private const val NO_SCRIPT_ID = -1L

        fun startIntent(context: Context, scriptId: Long): Intent =
            Intent(context, TeleprompterService::class.java).putExtra(EXTRA_SCRIPT_ID, scriptId)

        fun stopIntent(context: Context): Intent =
            Intent(context, TeleprompterService::class.java).setAction(ACTION_STOP)

        fun togglePlayPauseIntent(context: Context): Intent =
            Intent(context, TeleprompterService::class.java).setAction(ACTION_TOGGLE_PLAY_PAUSE)
    }
}
