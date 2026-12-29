package com.simbiri.artnovax.drawing

import kotlin.math.hypot

/**
 * Smooths a stroke while it grows by averaging every point with those around
 * it. Pens measure less often than they report, so fast curves would have
 * corners, and slow lines show every tremble.
 *
 * The same number of points on both sides keeps curves in place. Near the
 * ends fewer points are used, so the stroke still reaches the pen.
 */
internal class StrokeSmoother {
    private val measured = ArrayList<StrokePoint>()
    private val times = ArrayList<Long?>()
    private val lengths = ArrayList<Float>()
    private val smoothed = ArrayList<StrokePoint>()
    private var maxLength = 0f

    val points: List<StrokePoint> get() = smoothed
    val measuredPoints: List<StrokePoint> get() = measured

    /** The points before this one no longer change. */
    var stablePoints = 0
        private set

    fun start(
        strokeWidth: Float,
    ) {
        measured.clear()
        times.clear()
        lengths.clear()
        smoothed.clear()
        stablePoints = 0
        // Wide strokes hide more detail anyway.
        maxLength = strokeWidth.coerceAtMost(MAX_LENGTH)
    }

    /** Without [timeMillis] only close points are averaged. */
    fun add(
        point: StrokePoint,
        timeMillis: Long?,
    ) {
        val last = measured.lastOrNull()
        lengths += if (last == null) 0f else lengths.last() + hypot(point.x - last.x, point.y - last.y)
        measured += point
        times += timeMillis
        smoothed += point

        var isStable = true
        for (index in stablePoints..measured.lastIndex) {
            val reach = reachAt(index)
            smoothed[index] = average(index, reach)

            // A window that ends at the last point may still grow.
            isStable = isStable && (index + reach < measured.lastIndex || reach == MAX_REACH)
            if (isStable) stablePoints = index + 1
        }
    }

    /** How many points on each side belong together. */
    private fun reachAt(
        index: Int,
    ): Int {
        val limit = minOf(index, measured.lastIndex - index, MAX_REACH)
        var reach = 0
        while (reach < limit && belongTogether(index - reach - 1, index + reach + 1)) reach++
        return reach
    }

    private fun belongTogether(
        first: Int,
        last: Int,
    ): Boolean {
        val firstTime = times[first]
        val lastTime = times[last]
        val isBrief = firstTime != null && lastTime != null && lastTime - firstTime <= WINDOW_MILLIS

        return isBrief || lengths[last] - lengths[first] <= maxLength
    }

    /** Closer points count more. */
    private fun average(
        index: Int,
        reach: Int,
    ): StrokePoint {
        if (reach == 0) return measured[index]
        var x = 0f
        var y = 0f
        var pressure = 0f
        var total = 0f

        for (offset in -reach..reach) {
            val weight = (reach + 1 - kotlin.math.abs(offset)).toFloat()
            val point = measured[index + offset]
            x += point.x * weight
            y += point.y * weight
            pressure += point.pressure * weight
            total += weight
        }
        return StrokePoint(x / total, y / total, pressure / total)
    }

    private companion object {
        const val WINDOW_MILLIS = 24L
        const val MAX_LENGTH = 24f
        const val MAX_REACH = 32
    }
}
