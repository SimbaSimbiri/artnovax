package com.simbiri.artnovax.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.drawing.StrokePoint
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** How drawings are saved. All pens and platforms share it. */
@Serializable
internal class DrawingFile(
    val strokes: List<SavedStroke>,
    val version: Int = 1,
) {
    @Serializable
    class SavedStroke(
        val tool: DrawingTool,
        val color: Int,
        val width: Float,
        /** For every point x and y in tenths of a pixel and the pressure in percent. */
        val points: List<Int>,
    )

    fun toStrokes(): List<Stroke> = strokes.map { stroke ->
        Stroke(
            tool = stroke.tool,
            color = Color(stroke.color),
            width = stroke.width,
            points = stroke.points.chunked(3) { (x, y, pressure) -> StrokePoint(x / 10f, y / 10f, pressure / 100f) },
        )
    }

    companion object {
        fun of(
            strokes: List<Stroke>,
        ) = DrawingFile(
            strokes.map { stroke ->
                SavedStroke(
                    tool = stroke.tool,
                    color = stroke.color.toArgb(),
                    width = stroke.width,
                    points = stroke.points.flatMap {
                        listOf((it.x * 10).roundToInt(), (it.y * 10).roundToInt(), (it.pressure * 100).roundToInt())
                    },
                )
            }
        )
    }
}
