package com.floatingteleprompter.permissions

import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidAppPermissions @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppPermissions {

    override fun canDrawOverlays(): Boolean {
        if (Settings.canDrawOverlays(context)) return true
        // Android 8.0/8.1 bug: canDrawOverlays() may keep returning false right after the user grants the
        // permission. Accept the app op as well, but only when it explicitly says "allowed" (other modes
        // reported in that window are ambiguous and could mean "denied").
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.O_MR1) {
            val appOps = context.getSystemService(AppOpsManager::class.java)
            @Suppress("DEPRECATION") // unsafeCheckOpNoThrow only exists on API 29+.
            val mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
                Process.myUid(),
                context.packageName,
            )
            return mode == AppOpsManager.MODE_ALLOWED
        }
        return false
    }

    override fun areNotificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    override val canRequestNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}
