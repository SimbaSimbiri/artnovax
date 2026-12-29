package com.simbiri.artnovax.drawing

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrokeSmootherTest {
    private val smoother = StrokeSmoother()

    @Test
    fun `corners of a fast curve become round`() {
        // A pen that measures every 8 ms and reports points in between.
        val corners = List(24) { circle(it / 24.0 * 2 * PI, radius = 300.0) }
        val reported = corners.zipWithNext().flatMap { (from, to) ->
            List(4) { StrokePoint(from.x + (to.x - from.x) * it / 4, from.y + (to.y - from.y) * it / 4) }
        }
        smooth(reported, millisPerPoint = 2)

        assertTrue(sharpestTurn(reported) > 14, "before: ${sharpestTurn(reported)}")
        val middle = sharpestTurn(smoother.points.drop(8).dropLast(8))
        // A perfect circle turns 15 degrees in 4 points, so 3.75 at each.
        assertTrue(middle < 5, "after: $middle")
        // The ends are smoothed less, so that they stay where the pen was.
        assertTrue(sharpestTurn(smoother.points) < 8, "ends: ${sharpestTurn(smoother.points)}")

        // Averaging pulls curves inwards; at this extreme speed by 8 of 300 pixels at most.
        val moved = smoother.points.maxOf { abs(hypot(it.x - 500, it.y - 500) - 300) }
        assertTrue(moved < 8, "moved: $moved")
    }

    @Test
    fun `a slow trembling line becomes calmer`() {
        val trembling = List(200) { StrokePoint(100f + it, 100f + if (it % 2 == 0) 1.5f else -1.5f) }
        smooth(trembling, millisPerPoint = 20)

        assertTrue(smoother.points.drop(10).dropLast(10).all { abs(it.y - 100f) < 0.3f })
    }

    @Test
    fun `strokes keep their ends and straight lines stay straight`() {
        val line = List(60) { StrokePoint(10f + it * 5, 20f + it * 3, 0.5f) }
        smooth(line, millisPerPoint = 4)

        assertEquals(line.first(), smoother.points.first())
        assertEquals(line.last(), smoother.points.last())
        line.zip(smoother.points).forEach { (before, after) ->
            assertTrue(hypot(before.x - after.x, before.y - after.y) < 0.01f)
        }
    }

    @Test
    fun `points that were called stable never change`() {
        var known = emptyList<StrokePoint>()
        smoother.start(strokeWidth = 14f)

        repeat(300) {
            // Rests, moves slowly, and moves fast.
            val speed = listOf(0.0, 0.02, 0.2)[it / 100]
            smoother.add(circle(it * speed, radius = 200.0), it * 4L)
            val stable = smoother.points.take(smoother.stablePoints)

            assertEquals(known, stable.take(known.size))
            known = stable
        }
        assertTrue(known.size > 260, "stable: ${known.size}")
    }

    private fun smooth(points: List<StrokePoint>, millisPerPoint: Int) {
        smoother.start(strokeWidth = 14f)
        points.forEachIndexed { index, point -> smoother.add(point, index.toLong() * millisPerPoint) }
    }

    private fun circle(angle: Double, radius: Double) =
        StrokePoint((500 + radius * cos(angle)).toFloat(), (500 + radius * sin(angle)).toFloat())

    /** In degrees, between neighbouring segments. */
    private fun sharpestTurn(points: List<StrokePoint>): Double = points.windowed(3).maxOf { (first, second, third) ->
        val before = atan2((second.y - first.y).toDouble(), (second.x - first.x).toDouble())
        val after = atan2((third.y - second.y).toDouble(), (third.x - second.x).toDouble())
        val turn = abs(after - before)
        minOf(turn, 2 * PI - turn) * 180 / PI
    }
}
