package com.floatingteleprompter.overlay

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.floatingteleprompter.R

/** Persistent notification shown while the teleprompter window is on screen. */
internal object TeleprompterNotification {

    const val NOTIFICATION_ID = 1
    private const val CHANNEL_ID = "teleprompter"
    private const val REQUEST_OPEN_APP = 0
    private const val REQUEST_CLOSE = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.notification_channel_name))
            .setDescription(context.getString(R.string.notification_channel_description))
            .setShowBadge(false)
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun build(context: Context, scriptTitle: String?): Notification {
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
        }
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
            .addAction(R.drawable.ic_close, context.getString(R.string.action_close), close)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
