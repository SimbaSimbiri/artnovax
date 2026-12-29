package com.simbiri.artnovax.drawing

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows the current stroke above the drawing with less delay than Compose.
 */
internal interface LiveLayer {
    /** Lets the layer see the input that the canvas receives. */
    val inputModifier: Modifier

    @Composable
    fun Content(modifier: Modifier)

    /** Shows the [stroke], which may have grown since the last call. */
    fun show(stroke: Stroke)

    /** Hides the stroke together with the next frame of Compose. */
    fun hide()
}

/** Null where the platform has nothing faster than Compose. */
@Composable
internal expect fun rememberLiveLayer(): LiveLayer?
