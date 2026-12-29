package com.simbiri.artnovax.drawing

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for the fastest mode of the screen while it is used. Android would
 * slow the screen down, because it does not count strokes as movement.
 */
@Composable
internal fun FastestRefreshRate() {
    val context = LocalContext.current

    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val display = window?.decorView?.display
        val current = display?.mode
        val fastest = display?.supportedModes
            ?.filter { it.physicalWidth == current?.physicalWidth && it.physicalHeight == current.physicalHeight }
            ?.maxByOrNull { it.refreshRate }
        val before = window?.attributes?.preferredDisplayModeId ?: 0

        if (fastest != null) window.preferDisplayMode(fastest.modeId)
        onDispose { if (fastest != null) window.preferDisplayMode(before) }
    }
}

private fun Window.preferDisplayMode(id: Int) {
    attributes = attributes.apply { preferredDisplayModeId = id }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
