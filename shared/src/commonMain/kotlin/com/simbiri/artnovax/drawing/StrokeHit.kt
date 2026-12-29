package com.simbiri.artnovax.drawing

import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Finds the strokes that can be seen within [radius] of a position.
 * [strokes] are in the order in which they were drawn.
 */
internal fun visibleStrokesAt(
    strokes: List<Stroke>,
    x: Float,
    y: Float,
    radius: Float,
): List<Int> = strokes.indices.filter { index ->
    val stroke = strokes[index]
    stroke.tool != DrawingTool.ERASER && stroke.mayReach(x, y, radius) && isVisibleAt(strokes, index, x, y, radius)
}

/** False where an eraser has removed this part of the stroke later on. */
private fun isVisibleAt(
    strokes: List<Stroke>,
    index: Int,
    x: Float,
    y: Float,
    radius: Float,
): Boolean {
    val stroke = strokes[index]
    val reach = radius + stroke.width / 2
    val erasers = strokes.subList(index + 1, strokes.size)
        .filter { it.tool == DrawingTool.ERASER && it.mayReach(x, y, reach) }

    fun isErased(pointX: Float, pointY: Float) = erasers.any { eraser ->
        eraser.anySegment { from, to -> distance(pointX, pointY, from, to) <= eraser.width / 2 }
    }

    return stroke.anySegment { from, to ->
        if (distance(x, y, from, to) > reach) return@anySegment false
        if (erasers.isEmpty()) return@anySegment true

        val steps = ceil(hypot(to.x - from.x, to.y - from.y) / STEP).toInt().coerceAtLeast(1)
        (0..steps).any { step ->
            val pointX = from.x + (to.x - from.x) * step / steps
            val pointY = from.y + (to.y - from.y) * step / steps
            hypot(pointX - x, pointY - y) <= reach && !isErased(pointX, pointY)
        }
    }
}

/** A tap has a single point and counts as a segment without length. */
private inline fun Stroke.anySegment(
    matches: (from: StrokePoint, to: StrokePoint) -> Boolean,
): Boolean {
    if (points.size == 1) return matches(points[0], points[0])
    for (index in 1..points.lastIndex) {
        if (matches(points[index - 1], points[index])) return true
    }
    return false
}

private fun Stroke.mayReach(
    x: Float,
    y: Float,
    radius: Float,
): Boolean {
    val reach = radius + width / 2
    return x in bounds.left - reach..bounds.right + reach && y in bounds.top - reach..bounds.bottom + reach
}

private fun distance(
    x: Float,
    y: Float,
    from: StrokePoint,
    to: StrokePoint,
): Float {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val length = dx * dx + dy * dy
    val position = if (length == 0f) 0f else (((x - from.x) * dx + (y - from.y) * dy) / length).coerceIn(0f, 1f)

    return hypot(from.x + dx * position - x, from.y + dy * position - y)
}

private const val STEP = 2f
