package com.simbiri.artnovax.drawingtest

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.StrokePoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The same drawing on every device, so that results can be compared.
 *
 * Forty spirals are drawn in ten seconds with 240 points per second, about as
 * many as a good stylus sends.
 */
internal object StandardDrawing {
    const val STROKES = 40
    const val POINTS_PER_STROKE = 60
    const val STROKE_MILLIS = 250L

    private val COLORS = listOf(Color(0xFF5C1519), Color(0xFF2A1B1C), Color(0xFF76592F), Color(0xFF7A1C22))

    fun toolFor(
        stroke: Int,
    ): DrawingTool = when {
        stroke % 8 == 3 -> DrawingTool.MARKER
        stroke % 8 == 7 -> DrawingTool.ERASER
        else -> DrawingTool.PENCIL
    }

    fun colorFor(
        stroke: Int,
    ): Color = COLORS[stroke % COLORS.size]

    fun pointFor(
        stroke: Int,
        point: Int,
        size: IntSize,
    ): StrokePoint {
        val progress = point.toFloat() / (POINTS_PER_STROKE - 1)
        val angle = progress * 6 * PI + stroke
        val radius = progress * min(size.width, size.height) * 0.22f
        val centerX = size.width * (0.25f + 0.5f * ((stroke * 7) % 10) / 9f)
        val centerY = size.height * (0.25f + 0.5f * ((stroke * 3) % 10) / 9f)

        return StrokePoint(
            x = centerX + (radius * cos(angle)).toFloat(),
            y = centerY + (radius * sin(angle)).toFloat(),
            pressure = 0.3f + 0.7f * sin(progress * PI).toFloat(),
        )
    }
}
