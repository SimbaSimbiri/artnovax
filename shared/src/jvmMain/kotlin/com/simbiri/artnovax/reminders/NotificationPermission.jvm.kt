package com.simbiri.artnovax.reminders

import androidx.compose.runtime.Composable

@Composable
actual fun rememberNotificationPermission(): NotificationPermission = AlwaysGranted

private object AlwaysGranted : NotificationPermission {
    override val isGranted = true

    override fun request() = Unit
}

actual val remindsWhenClosed: Boolean = false
