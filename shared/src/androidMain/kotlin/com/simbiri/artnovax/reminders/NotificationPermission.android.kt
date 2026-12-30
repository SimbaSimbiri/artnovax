package com.simbiri.artnovax.reminders

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
actual fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(NotificationManager::class.java) }
    var isGranted by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    // The user may come back from the settings of the device.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isGranted = manager.areNotificationsEnabled() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        isGranted = result
        // Android does not ask a third time and refuses at once.
        if (!result && !context.mayAskAgain()) context.openNotificationSettings()
    }
    return object : NotificationPermission {
        override val isGranted = isGranted

        override fun request() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.openNotificationSettings()
            }
        }
    }
}

actual val remindsWhenClosed: Boolean = true

private fun Context.mayAskAgain(): Boolean {
    var context = this
    while (context !is Activity) context = (context as? ContextWrapper)?.baseContext ?: return true
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
}

private fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(Settings.ACTION_SETTINGS)
    }
    startActivity(intent)
}
