package com.simbiri.artnovax.reminders

import androidx.compose.runtime.Composable

/** Whether the app may show notifications, and how to ask for it. */
interface NotificationPermission {
    val isGranted: Boolean

    /** Asks, or opens the settings of the device when asking is not possible. */
    fun request()
}

@Composable
expect fun rememberNotificationPermission(): NotificationPermission

/** False where reminders only appear while the app is open. */
expect val remindsWhenClosed: Boolean
