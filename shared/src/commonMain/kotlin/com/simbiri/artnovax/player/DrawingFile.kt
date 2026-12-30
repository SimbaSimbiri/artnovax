package com.simbiri.artnovax.player

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.LAYER_COUNT
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.drawing.StrokePoint
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

class Drawing(
    val strokes: List<Stroke>,
    val page: Size?,
    val hiddenLayers: Set<Int> = emptySet(),
) {
    val visibleStrokes: List<Stroke> get() = strokes.filter { it.layer !in hiddenLayers }
}

/** How drawings are saved. All pens and platforms share it. */
@Serializable
internal class DrawingFile(
    val strokes: List<SavedStroke>,
    /** Missing in drawings from before pages existed. */
    val pageWidth: Float? = null,
    val pageHeight: Float? = null,
    val hiddenLayers: Set<Int> = emptySet(),
    val version: Int = 1,
) {
    @Serializable
    class SavedStroke(
        val tool: DrawingTool,
        val color: Int,
        val width: Float,
        /** For every point x and y in tenths of a pixel and the pressure in percent. */
        val points: List<Int>,
        /** Missing in drawings from before opacity and layers existed, like [layer]. */
        val opacity: Float = 1f,
        val layer: Int = 0,
    )

    fun toDrawing() = Drawing(
        strokes = toStrokes(),
        page = if (pageWidth == null || pageHeight == null) null else Size(pageWidth, pageHeight),
        hiddenLayers = hiddenLayers,
    )

    private fun toStrokes(): List<Stroke> = strokes.map { stroke ->
        Stroke(
            tool = stroke.tool,
            color = Color(stroke.color),
            width = stroke.width,
            points = stroke.points.chunked(3) { (x, y, pressure) -> StrokePoint(x / 10f, y / 10f, pressure / 100f) },
            opacity = stroke.opacity.coerceIn(0f, 1f),
            layer = stroke.layer.coerceIn(0, LAYER_COUNT - 1),
        )
    }

    companion object {
        fun of(
            drawing: Drawing,
        ) = DrawingFile(
            pageWidth = drawing.page?.width,
            pageHeight = drawing.page?.height,
            hiddenLayers = drawing.hiddenLayers,
            strokes = drawing.strokes.map { stroke ->
                SavedStroke(
                    tool = stroke.tool,
                    color = stroke.color.toArgb(),
                    width = stroke.width,
                    points = stroke.points.flatMap {
                        listOf((it.x * 10).roundToInt(), (it.y * 10).roundToInt(), (it.pressure * 100).roundToInt())
                    },
                    opacity = stroke.opacity,
                    layer = stroke.layer,
                )
            },
        )
    }
}
