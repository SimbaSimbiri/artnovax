package com.simbiri.artnovax.drawing

import androidx.compose.ui.graphics.Color

enum class DrawingTool {
    /** Opaque; pressure changes the width. */
    PENCIL,

    /** Wide and see-through; crossing itself does not darken a stroke. */
    MARKER,
    ERASER,
}

/**
 * One point of a stroke in canvas pixels. Pressure ranges from 0 to 1 and is
 * 1 for devices that cannot measure it.
 */
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
)

data class Stroke(
    val tool: DrawingTool,
    val color: Color,
    val width: Float,
    val points: List<StrokePoint>,
)
