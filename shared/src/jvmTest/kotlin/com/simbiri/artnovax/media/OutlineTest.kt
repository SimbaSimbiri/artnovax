package com.simbiri.artnovax.media

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.simbiri.artnovax.drawing.DrawingBoard
import com.simbiri.artnovax.drawing.DrawingState
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.Outline
import com.simbiri.artnovax.runUiTest
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OutlineTest {
    private val white = 0xFFFFFFFF.toInt()

    /** A disc with a grain of dust beside it. */
    private fun disc(inside: Int, outside: Int) = Pixels(300, 200, IntArray(300 * 200) {
        val x = it % 300
        val y = it / 300
        if (hypot(x - 150f, y - 100f) < 60 || (x == 20 && y == 20)) inside else outside
    })

    @Test
    fun `shapes become lines around empty areas`() {
        // The last two are equally bright.
        listOf(0xFF20304A to 0xFFF0E8D0, 0xFFF0E8D0 to 0xFF20304A, 0xFFD04040 to 0xFF407F40).forEach { (inside, outside) ->
            val outline = outlineOf(disc(inside.toInt(), outside.toInt()), detail = 0.5f)
            fun at(x: Int, y: Int) = outline.colors[y * 300 + x]

            assertEquals(white, at(150, 100))
            assertEquals(white, at(5, 100))
            assertEquals(white, at(20, 20))
            listOf(85..95, 205..215).forEach { edge -> assertTrue(edge.any { at(it, 100) != white }) }
        }
    }

    @Test
    fun `only the lines remain on the page`() {
        val lines = linesOf(Pixels(3, 1, intArrayOf(white, 0xFF2A1B1C.toInt(), 0xFF958D8E.toInt())))
        val alphas = lines.colors.map { it ushr 24 }
        assertEquals(listOf(0, 255), alphas.take(2))
        assertTrue(alphas[2] in 100..150)
    }

    @Test
    fun `files keep the outline exactly`() = runUiTest(Size(100f, 100f)) {
        val outline = outlineOf(disc(0xFF000000.toInt(), white), detail = 1f)
        assertTrue(readPixels(pngOf(outline)).colors.contentEquals(outline.colors))
        val small = readPixels(pngOf(outline), maxSide = 150)
        assertEquals(150 to 100, small.width to small.height)
    }

    @Test
    fun `paint goes below the lines and no eraser removes them`() = runUiTest(Size(800f, 1_200f)) {
        val line = Pixels(100, 100, IntArray(100 * 100) { if (it % 100 in 48..51) 0xFF2A1B1C.toInt() else 0 })
        val state = DrawingState().apply { width = 60f; color = androidx.compose.ui.graphics.Color.Yellow }
        setContent { DrawingBoard(state, outline = Outline(pictureOf(line), "A line")) }
        val page = onNodeWithContentDescription("Drawing area. A line")
        fun colorAt(part: Float) = page.captureToImage().toPixelMap().let { it[(it.width * part).toInt(), it.height / 2] }
        val ink = colorAt(0.5f)
        val paper = colorAt(0.4f)
        assertNotEquals(ink, paper)

        fun swipe() = page.performTouchInput { swipe(Offset(width * 0.2f, height / 2f), Offset(width * 0.8f, height / 2f)) }
        swipe()
        waitForIdle()
        assertEquals(ink, colorAt(0.5f))
        assertNotEquals(paper, colorAt(0.4f))
        assertEquals(1, state.strokes.size)

        state.tool = DrawingTool.ERASER
        swipe()
        waitForIdle()
        assertEquals(ink, colorAt(0.5f))
        assertEquals(paper, colorAt(0.4f))
    }

    @Test
    fun `an outline fits on every page`() = runUiTest(Size(100f, 100f)) {
        val outline = Outline(pictureOf(Pixels(200, 100, IntArray(20_000))), null)
        listOf(Rect(0f, 0f, 400f, 900f), Rect(50f, 20f, 900f, 300f)).forEach { page ->
            val area = outline.areaOn(page)
            assertTrue(area.left >= page.left && area.right <= page.right && area.top >= page.top && area.bottom <= page.bottom)
            assertEquals(2f, area.width / area.height, 0.01f)
            assertEquals(page.center.x, area.center.x, 0.01f)
        }
    }
}
