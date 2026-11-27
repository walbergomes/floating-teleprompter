package com.floatingteleprompter.permissions

/** Read-only view of the permissions the teleprompter depends on. */
interface AppPermissions {

    /** SYSTEM_ALERT_WINDOW: required to show the floating window over the camera app. */
    fun canDrawOverlays(): Boolean

    /** Whether notifications from this app are shown (permission granted and not disabled in settings). */
    fun areNotificationsEnabled(): Boolean

    /** True on Android 13+, where POST_NOTIFICATIONS is a runtime permission the app can ask for. */
    val canRequestNotificationPermission: Boolean
}
