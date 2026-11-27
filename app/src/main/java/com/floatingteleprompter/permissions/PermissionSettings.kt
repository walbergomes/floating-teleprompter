package com.floatingteleprompter.permissions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Opens the system screen where the user grants "display over other apps".
 *
 * Since Android 11 the package in the URI is ignored and the user lands on the list of apps, so the UI
 * must tell them to look for this app there.
 */
fun Context.openOverlayPermissionSettings() {
    startSettings(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()),
    )
}

/** Opens this app's notification settings, for when the runtime request can no longer be shown. */
fun Context.openNotificationSettings() {
    startSettings(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
    )
}

/** Some OEM builds lack the specific settings screen; fall back to the app details page. */
private fun Context.startSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    }
}
