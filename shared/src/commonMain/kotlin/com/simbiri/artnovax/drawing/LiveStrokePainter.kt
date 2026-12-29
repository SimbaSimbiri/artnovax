package com.simbiri.artnovax.drawing

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A stroke that is still being drawn. Points from [measuredPoints] on are
 * predicted and may be wrong. Every stroke has its own [id].
 */
internal class LiveStroke(
    val id: Int,
    val stroke: Stroke,
    val measuredPoints: Int = stroke.points.size,
)

/**
 * Draws a growing stroke on a canvas that keeps its content, replacing only
 * the part that changed since the last time.
 */
internal class LiveStrokePainter {
    private val renderer = StrokeRenderer()
    private val clearPaint = Paint().apply { blendMode = BlendMode.Clear }
    private var previous: LiveStroke? = null

    /** Null removes everything. */
    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        current: LiveStroke?,
    ) {
        val everything = Rect(0f, 0f, width.toFloat(), height.toFloat())
        val before = previous
        previous = current

        val changed = if (current != null && before?.id == current.id) {
            // The last measured segment also changes when a point follows it.
            val firstChanged = (before.measuredPoints - 2).coerceAtLeast(0)
            boundsFrom(before.stroke, firstChanged).union(boundsFrom(current.stroke, firstChanged)).intersect(everything)
        } else {
            everything
        }
        if (changed.isEmpty) return

        canvas.save()
        canvas.clipRect(changed)
        canvas.drawRect(changed, clearPaint)
        current?.let { renderer.draw(canvas, it.stroke, visible = changed) }
        canvas.restore()
    }

    /** Whole pixels, because smoothed edges of the area would stay visible. */
    private fun boundsFrom(
        stroke: Stroke,
        fromPoint: Int,
    ): Rect {
        val points = stroke.points
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY

        for (index in fromPoint.coerceAtMost(points.lastIndex)..points.lastIndex) {
            val point = points[index]
            left = minOf(left, point.x)
            top = minOf(top, point.y)
            right = maxOf(right, point.x)
            bottom = maxOf(bottom, point.y)
        }
        val margin = stroke.width / 2 + EDGE

        return Rect(floor(left - margin), floor(top - margin), ceil(right + margin), ceil(bottom + margin))
    }

    private fun Rect.union(other: Rect) =
        Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

    private companion object {
        const val EDGE = 2f
    }
}
