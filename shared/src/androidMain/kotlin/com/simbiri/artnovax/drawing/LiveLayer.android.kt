package com.simbiri.artnovax.drawing

import android.os.Build
import android.view.Choreographer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun rememberLiveLayer(
    pen: Pen,
): LiveLayer? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null

    val context = LocalContext.current
    val inputView = LocalView.current
    return remember(pen, context, inputView) {
        when (pen) {
            Pen.STANDARD -> null
            Pen.FAST -> FrontBufferLayer(context, inputView)
            Pen.ANDROID_INK -> InkLayer(context, inputView)
        }
    }
}

/** Farther than any screen is wide. */
internal const val HIDDEN_LAYER = 100_000f

/** Runs the [action] when a layer that just moved away is no longer visible. */
internal fun afterHiding(
    action: () -> Unit,
) = afterFrames(FRAMES_UNTIL_HIDDEN, action)

private fun afterFrames(
    count: Int,
    action: () -> Unit,
) {
    Choreographer.getInstance().postFrameCallback {
        if (count == 1) action() else afterFrames(count - 1, action)
    }
}

private const val FRAMES_UNTIL_HIDDEN = 3
