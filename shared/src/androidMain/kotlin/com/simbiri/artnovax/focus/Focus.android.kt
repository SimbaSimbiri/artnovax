package com.simbiri.artnovax.focus

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect

@Composable
actual fun rememberSilencer(): Silencer {
    val context = LocalContext.current
    val rule = remember { quietRule(context) }
    var isAllowed by remember { mutableStateOf(rule?.isAllowed == true) }
    // The user may come back from the settings of the device.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isAllowed = rule?.isAllowed == true }

    return object : Silencer {
        override val isSupported = rule != null
        override val isAllowed = isAllowed

        override fun openSettings() = context.openQuietSettings()
    }
}

@Composable
internal actual fun KeepFocus(
    settings: FocusSettings,
) {
    val context = LocalContext.current
    if (settings.isFullScreen) FullScreen(context)
    if (!settings.isSilent) return

    val rule = remember { quietRule(context) } ?: return
    LifecycleStartEffect(rule) {
        rule.start()
        onStopOrDispose { rule.stop() }
    }
}

/** Swiping from the edge shows the bars for a moment. */
@Composable
private fun FullScreen(
    context: Context,
) = DisposableEffect(context) {
    val window = context.activity()?.window
    val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    bars?.hide(WindowInsetsCompat.Type.systemBars())
    onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
}

private fun quietRule(
    context: Context,
): QuietRule? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) QuietRule(context.applicationContext) else null

private fun Context.activity(): Activity? {
    var context = this
    while (context !is Activity) context = (context as? ContextWrapper)?.baseContext ?: return null
    return context
}

private fun Context.openQuietSettings() {
    try {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        // Some devices hide this page.
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
