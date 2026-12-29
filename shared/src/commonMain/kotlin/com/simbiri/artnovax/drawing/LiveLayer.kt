package com.simbiri.artnovax.drawing

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows the current stroke above the drawing with less delay than Compose.
 */
internal interface LiveLayer {
    /** Lets the layer see the input that the canvas receives. */
    val inputModifier: Modifier

    /** False when pressure does not change the width of its strokes. */
    val showsPressure: Boolean

    @Composable
    fun Content(modifier: Modifier)

    /**
     * Shows the [stroke], which may have grown since the last call. Its points
     * from [stablePoints] on may still change. [measuredPoints] are the same
     * points before smoothing.
     */
    fun show(
        stroke: Stroke,
        stablePoints: Int,
        measuredPoints: List<StrokePoint>,
    )

    /** Hides the stroke together with the next frame of Compose. */
    fun hide()
}

/** Null when Compose itself should show the current stroke. */
@Composable
internal expect fun rememberLiveLayer(
    pen: Pen,
): LiveLayer?
