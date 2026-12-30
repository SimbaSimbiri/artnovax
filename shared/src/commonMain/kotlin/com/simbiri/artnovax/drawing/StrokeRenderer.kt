package com.simbiri.artnovax.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin

/**
 * Draws strokes as smooth curves through the middles between their points.
 *
 * Segment i connects the middle before point i to the middle after it. Once
 * a further point exists it no longer changes, so finished segments never
 * have to be drawn again.
 */
internal class StrokeRenderer {
    private val path = Path()
    private val paint = Paint().apply {
        style = PaintingStyle.Stroke
        strokeCap = StrokeCap.Round
        strokeJoin = StrokeJoin.Round
        isAntiAlias = true
    }
    private val blendPaint = Paint()

    /**
     * Draws the segments after [fromPoint] and the end up to the last point.
     * Segments outside of [visible] may be skipped.
     */
    fun draw(
        canvas: Canvas,
        stroke: Stroke,
        fromPoint: Int = 0,
        visible: Rect? = null,
    ) {
        val points = stroke.points
        if (points.isEmpty()) return

        prepare(stroke)
        if (stroke.tool == DrawingTool.PENCIL && points.size > 1) {
            // Its segments overlap, which would show as dark spots. So a
            // see-through pencil is drawn opaque first and blended as a whole.
            val isBlended = stroke.opacity < 1f
            if (isBlended) {
                blendPaint.alpha = stroke.opacity
                canvas.saveLayer(visible ?: areaOf(stroke), blendPaint)
            }
            drawSegments(canvas, stroke, fromPoint, points.lastIndex, visible)
            val last = points.last()
            paint.strokeWidth = widthAt(stroke, points.lastIndex)
            canvas.drawLine(middleBefore(points, points.lastIndex), Offset(last.x, last.y), paint)
            if (isBlended) canvas.restore()
        } else {
            drawWhole(canvas, points)
        }
    }

    /** Draws only the finished pencil segments from one point to another. */
    fun drawSegments(
        canvas: Canvas,
        stroke: Stroke,
        fromPoint: Int,
        toPoint: Int,
        visible: Rect? = null,
    ) {
        prepare(stroke)

        for (index in fromPoint until toPoint) {
            if (visible != null && !touches(visible, stroke, index)) continue
            val start = middleBefore(stroke.points, index)
            val end = middleBefore(stroke.points, index + 1)
            val control = stroke.points[index]

            path.rewind()
            path.moveTo(start.x, start.y)
            path.quadraticTo(control.x, control.y, end.x, end.y)
            paint.strokeWidth = widthAt(stroke, index)
            canvas.drawPath(path, paint)
        }
    }

    /** One path, so that a see-through stroke covers itself evenly. */
    private fun drawWhole(
        canvas: Canvas,
        points: List<StrokePoint>,
    ) {
        val first = points.first()
        path.rewind()
        path.moveTo(first.x, first.y)

        for (index in 0 until points.lastIndex) {
            val control = points[index]
            val end = middleBefore(points, index + 1)
            path.quadraticTo(control.x, control.y, end.x, end.y)
        }

        // Also turns a single tap into a dot.
        val last = points.last()
        path.lineTo(last.x + if (points.size == 1) DOT_LENGTH else 0f, last.y)
        canvas.drawPath(path, paint)
    }

    private fun prepare(
        stroke: Stroke,
    ) {
        paint.blendMode = if (stroke.tool == DrawingTool.ERASER) BlendMode.Clear else BlendMode.SrcOver
        paint.color = stroke.color
        paint.alpha = when (stroke.tool) {
            DrawingTool.MARKER -> MARKER_ALPHA * stroke.opacity
            // Longer pencil strokes are blended as a whole.
            DrawingTool.PENCIL -> if (stroke.points.size > 1) 1f else stroke.opacity
            DrawingTool.ERASER, DrawingTool.STROKE_ERASER -> 1f
        }
        paint.strokeWidth = stroke.width
    }

    /** Not from [Stroke.bounds], because the stroke may still grow. */
    private fun areaOf(
        stroke: Stroke,
    ): Rect {
        val points = stroke.points
        return Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
            .inflate(stroke.width)
    }

    private fun touches(
        area: Rect,
        stroke: Stroke,
        index: Int,
    ): Boolean {
        val point = stroke.points[index]
        val before = stroke.points[(index - 1).coerceAtLeast(0)]
        val after = stroke.points[index + 1]
        val margin = stroke.width

        return maxOf(point.x, before.x, after.x) + margin >= area.left &&
            minOf(point.x, before.x, after.x) - margin <= area.right &&
            maxOf(point.y, before.y, after.y) + margin >= area.top &&
            minOf(point.y, before.y, after.y) - margin <= area.bottom
    }

    private fun widthAt(
        stroke: Stroke,
        index: Int,
    ): Float = stroke.width * (MIN_PENCIL_WIDTH + (1f - MIN_PENCIL_WIDTH) * stroke.points[index].pressure)

    private fun middleBefore(
        points: List<StrokePoint>,
        index: Int,
    ): Offset {
        val point = points[index]
        if (index == 0) return Offset(point.x, point.y)
        val previous = points[index - 1]

        return Offset((previous.x + point.x) / 2, (previous.y + point.y) / 2)
    }

    private companion object {
        const val MIN_PENCIL_WIDTH = 0.25f
        const val DOT_LENGTH = 0.01f
    }
}

/**
 * Draws the layers of a finished drawing from the lowest to the highest. An
 * eraser only reaches its own layer.
 */
internal fun StrokeRenderer.drawLayers(
    canvas: Canvas,
    strokes: List<Stroke>,
    area: Rect,
) {
    strokes.groupBy { it.layer }.toList().sortedBy { (layer, _) -> layer }.forEach { (_, layerStrokes) ->
        canvas.saveLayer(area, Paint())
        layerStrokes.forEach { draw(canvas, it) }
        canvas.restore()
    }
}

/** How much a marker covers. */
internal const val MARKER_ALPHA = 0.4f
