package com.floatingteleprompter.overlay

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.floatingteleprompter.R
import com.floatingteleprompter.scroll.ScrollPhase

/** The play/pause action shown in the notification for the current scroll phase. */
internal enum class PlaybackAction(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Pause(R.string.action_pause, R.drawable.ic_pause),
    Resume(R.string.action_resume, R.drawable.ic_play),
    Start(R.string.action_play, R.drawable.ic_play),
    ;

    companion object {
        fun of(phase: ScrollPhase): PlaybackAction = when (phase) {
            ScrollPhase.Playing, ScrollPhase.CountingDown, ScrollPhase.Holding -> Pause
            ScrollPhase.Paused -> Resume
            ScrollPhase.Ready, ScrollPhase.Finished -> Start
        }
    }
}

/** Persistent notification shown while the teleprompter window is on screen. */
internal object TeleprompterNotification {

    const val NOTIFICATION_ID = 1
    private const val CHANNEL_ID = "teleprompter"
    private const val REQUEST_OPEN_APP = 0
    private const val REQUEST_CLOSE = 1
    private const val REQUEST_PLAY_PAUSE = 2

    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.notification_channel_name))
            .setDescription(context.getString(R.string.notification_channel_description))
            .setShowBadge(false)
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun build(context: Context, scriptTitle: String?, playbackAction: PlaybackAction): Notification {
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
        }
        val playPause = PendingIntent.getService(
            context,
            REQUEST_PLAY_PAUSE,
            TeleprompterService.togglePlayPauseIntent(context),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val close = PendingIntent.getService(
            context,
            REQUEST_CLOSE,
            TeleprompterService.stopIntent(context),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_teleprompter)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(scriptTitle?.ifBlank { context.getString(R.string.script_untitled) })
            .setContentIntent(openApp)
            .addAction(playbackAction.icon, context.getString(playbackAction.label), playPause)
            .addAction(R.drawable.ic_close, context.getString(R.string.action_close), close)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
