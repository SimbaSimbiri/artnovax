package com.simbiri.artnovax.drawing

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveStrokePainterTest {
    // Compose prepares its graphics when the first scene is created.
    init {
        ImageComposeScene(width = 1, height = 1).close()
    }

    private val image = ImageBitmap(SIZE, SIZE)
    private val canvas = Canvas(image)
    private val painter = LiveStrokePainter()

    @Test
    fun `a stroke drawn bit by bit looks like the finished stroke`() {
        val strokes = listOf(DrawingTool.PENCIL, DrawingTool.MARKER).flatMap { tool ->
            listOf(1f, 0.5f).map { Stroke(tool, Color.Black, 14f, knot(), opacity = it) }
        }
        strokes.forEachIndexed { id, stroke ->
            for (count in 1..stroke.points.size step 3) show(id, stroke, count)
            show(id, stroke, stroke.points.size)

            assertLooksLike(stroke)
        }
    }

    @Test
    fun `wrong predictions disappear`() {
        val stroke = Stroke(DrawingTool.PENCIL, Color.Black, 14f, knot())

        for (count in 1..stroke.points.size) {
            val last = stroke.points[count - 1]
            val predicted = listOf(StrokePoint(last.x + 15, last.y - 9, 1f), StrokePoint(last.x + 30, last.y - 25, 1f))
            painter.draw(
                canvas, SIZE, SIZE,
                LiveStroke(1, stroke.copy(points = stroke.points.take(count) + predicted), stablePoints = count),
            )
        }
        show(1, stroke, stroke.points.size)

        assertLooksLike(stroke)
    }

    @Test
    fun `nothing remains of the stroke before`() {
        show(1, Stroke(DrawingTool.PENCIL, Color.Black, 14f, knot()), 100)
        val next = Stroke(DrawingTool.PENCIL, Color.Black, 6f, listOf(StrokePoint(10f, 10f), StrokePoint(30f, 10f)))
        show(2, next, 2)
        assertLooksLike(next)

        painter.draw(canvas, SIZE, SIZE, null)
        assertEquals(0, alphas(image).count { it > 0f })
    }

    private fun show(id: Int, stroke: Stroke, count: Int) =
        painter.draw(canvas, SIZE, SIZE, LiveStroke(id, stroke.copy(points = stroke.points.take(count))))

    /** Smoothed edges vary a little with the area that is redrawn. */
    private fun assertLooksLike(stroke: Stroke) {
        val expected = ImageBitmap(SIZE, SIZE).also { StrokeRenderer().draw(Canvas(it), stroke) }
        val strongest = alphas(expected).max()
        val different = alphas(expected).zip(alphas(image)).count { (first, second) -> abs(first - second) > 0.3f * strongest }
        assertTrue(strongest > 0.1f)
        assertTrue(different <= 3, "${stroke.tool} with opacity ${stroke.opacity}: $different pixels differ")
    }

    private fun alphas(bitmap: ImageBitmap): List<Float> = bitmap.toPixelMap().let { map ->
        List(SIZE * SIZE) { map[it % SIZE, it / SIZE].alpha }
    }

    /** Crosses itself and leaves the canvas in places. */
    private fun knot() = List(200) {
        val angle = it / 12.0
        StrokePoint((100 + 105 * cos(angle)).toFloat(), (100 + 80 * sin(angle * 1.7)).toFloat(), (it % 40) / 40f)
    }

    private companion object {
        const val SIZE = 200
    }
}
