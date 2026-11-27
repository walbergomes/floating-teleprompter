package com.floatingteleprompter.testing

import com.floatingteleprompter.permissions.AppPermissions

class FakeAppPermissions(
    var overlayGranted: Boolean = false,
    var notificationsEnabled: Boolean = false,
    override var canRequestNotificationPermission: Boolean = true,
) : AppPermissions {

    override fun canDrawOverlays(): Boolean = overlayGranted

    override fun areNotificationsEnabled(): Boolean = notificationsEnabled
}
