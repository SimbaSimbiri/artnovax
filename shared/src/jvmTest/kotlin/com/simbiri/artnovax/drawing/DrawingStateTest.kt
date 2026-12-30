package com.simbiri.artnovax.drawing

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawingStateTest {
    // Compose prepares its graphics when the first scene is created.
    init {
        ImageComposeScene(width = 1, height = 1).close()
    }

    private val state = DrawingState().apply { resize(IntSize(SIZE, SIZE)) }

    @Test
    fun `sixty strokes can be undone and redone`() {
        repeat(60) { line(y = 5f + it * 3) }
        val complete = pixels()

        repeat(60) { state.undo() }
        assertFalse(state.canUndo)
        assertEquals(setOf(Color.Transparent), pixels().toSet())

        repeat(60) { state.redo() }
        assertFalse(state.canRedo)
        assertEquals(complete, pixels())
    }

    @Test
    fun `a new stroke forgets what was undone`() {
        line(y = 20f)
        state.undo()
        line(y = 40f)

        assertFalse(state.canRedo)
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `the eraser removes strokes and undo brings them back`() {
        line(y = 100f)
        assertEquals(1f, pixelAt(100, 100).alpha)

        line(y = 100f, tool = DrawingTool.ERASER, width = 30f)
        assertEquals(0f, pixelAt(100, 100).alpha)

        state.undo()
        assertEquals(1f, pixelAt(100, 100).alpha)
    }

    @Test
    fun `the stroke eraser removes whole strokes in one step`() {
        listOf(50f, 100f, 150f).forEach { line(y = it) }
        val complete = pixels()

        // One fast movement across the first two lines.
        eraseStrokes(StrokePoint(100f, 20f), StrokePoint(100f, 120f))
        assertEquals(listOf(150f), state.strokes.map { it.points.first().y })
        assertEquals(0f, pixelAt(30, 50).alpha)
        assertEquals(0f, pixelAt(170, 100).alpha)

        state.undo()
        assertEquals(complete, pixels())
        assertEquals(listOf(50f, 100f, 150f), state.strokes.map { it.points.first().y })

        state.redo()
        assertEquals(1, state.strokes.size)
        state.undo()
        repeat(3) { state.undo() }
        assertFalse(state.canUndo)
    }

    @Test
    fun `the stroke eraser leaves other strokes and undo alone when it touches nothing`() {
        line(y = 50f)
        state.undo()
        line(y = 150f)
        state.undo()

        eraseStrokes(StrokePoint(100f, 80f), StrokePoint(120f, 90f))

        assertTrue(state.canRedo)
        assertFalse(state.canUndo)
    }

    @Test
    fun `the stroke eraser ignores parts that were already rubbed out`() {
        line(y = 100f)
        state.tool = DrawingTool.ERASER
        state.width = 60f
        state.start(StrokePoint(100f, 100f))
        state.finish()

        eraseStrokes(StrokePoint(100f, 100f))
        assertEquals(2, state.strokes.size)

        eraseStrokes(StrokePoint(40f, 100f))
        assertEquals(listOf(DrawingTool.ERASER), state.strokes.map { it.tool })
    }

    @Test
    fun `cancelling the stroke eraser brings everything back`() {
        line(y = 100f)
        val before = pixels()
        state.tool = DrawingTool.STROKE_ERASER
        state.start(StrokePoint(100f, 100f))
        assertEquals(0, state.strokes.size)

        state.cancel()

        assertEquals(before, pixels())
        state.undo()
        assertFalse(state.canUndo)
    }

    @Test
    fun `a stroke looks the same while drawing and afterwards`() {
        (DrawingTool.entries - DrawingTool.STROKE_ERASER).forEach { tool ->
            state.clear()
            line(y = 100f)
            state.tool = tool
            state.width = 20f
            curve().forEachIndexed { index, point -> if (index == 0) state.start(point) else state.extend(point) }
            val live = pixels()

            state.finish()
            assertClose(live, pixels(), "$tool finished")
            state.undo()
            state.redo()
            assertClose(live, pixels(), "$tool redrawn")
        }
    }

    @Test
    fun `marker strokes do not darken where they cross themselves`() {
        state.tool = DrawingTool.MARKER
        state.color = Color.Black
        state.width = 20f
        state.start(StrokePoint(40f, 100f))
        listOf(StrokePoint(160f, 100f), StrokePoint(40f, 100f), StrokePoint(160f, 100f)).forEach(state::extend)
        state.finish()

        assertEquals(0.4f, pixelAt(100, 100).alpha, absoluteTolerance = 0.02f)
    }

    @Test
    fun `clearing can be undone`() {
        line(y = 50f)
        line(y = 100f)
        val before = pixels()

        state.clear()
        assertTrue(state.isEmpty)
        state.undo()

        assertEquals(before, pixels())
        assertEquals(2, state.strokes.size)
    }

    @Test
    fun `an opened drawing can be continued and undone`() {
        line(y = 50f)
        line(y = 100f)
        val before = pixels()
        val opened = DrawingState().apply { resize(IntSize(SIZE, SIZE)) }
        opened.open(state.strokes.toList(), state.pageSize)

        assertEquals(before, ImageBitmap(SIZE, SIZE).also { opened.draw(Canvas(it)) }.toPixelMap().let { map ->
            List(SIZE * SIZE) { map[it % SIZE, it / SIZE] }
        })
        assertEquals(0, opened.changeCount)
        repeat(2) { opened.undo() }
        assertTrue(opened.isEmpty && !opened.canUndo)
    }

    @Test
    fun `selecting a tool twice puts it away`() {
        state.toggle(DrawingTool.STROKE_ERASER)
        assertEquals(DrawingTool.STROKE_ERASER, state.tool)
        state.toggle(DrawingTool.STROKE_ERASER)
        assertEquals(DrawingTool.PENCIL, state.tool)

        state.toggle(DrawingTool.MARKER)
        state.toggle(DrawingTool.ERASER)
        state.toggle(DrawingTool.STROKE_ERASER)
        state.toggle(DrawingTool.STROKE_ERASER)
        assertEquals(DrawingTool.MARKER, state.tool)

        state.toggle(DrawingTool.MARKER)
        assertEquals(DrawingTool.PENCIL, state.tool)
    }

    @Test
    fun `cancelling removes a long stroke completely`() {
        line(y = 50f)
        val before = pixels()

        state.start(StrokePoint(10f, 150f))
        repeat(600) { state.extend(StrokePoint(10f + it % 180, 150f)) }
        state.cancel()

        assertEquals(before, pixels())
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `a tap leaves a dot and pressure changes the width`() {
        state.width = 20f
        state.start(StrokePoint(30f, 30f))
        state.finish()
        assertTrue(pixelAt(30, 30).alpha > 0.9f)

        fun thickness(pressure: Float): Int {
            state.clear()
            state.start(StrokePoint(20f, 100f, pressure))
            (1..10).forEach { state.extend(StrokePoint(20f + it * 16, 100f, pressure)) }
            state.finish()
            return (0 until SIZE).count { pixelAt(100, it).alpha > 0.5f }
        }
        assertEquals(20, thickness(1f), "full pressure")
        assertTrue(thickness(0.2f) in 7..9)
    }

    @Test
    fun `turning the screen shows the whole page and turning back changes nothing`() {
        val wide = DrawingState().apply { resize(IntSize(400, 200)) }
        wide.width = 12f
        wide.start(StrokePoint(10f, 100f))
        (1..38).forEach { wide.extend(StrokePoint(10f + it * 10, 100f)) }
        wide.finish()
        val before = picture(wide, 400, 200)

        wide.resize(IntSize(200, 400))
        val turned = picture(wide, 200, 400)
        // The page is half as large and in the middle, with both ends of the line.
        assertEquals(1f, turned[8, 200].alpha)
        assertEquals(1f, turned[192, 200].alpha)
        assertEquals(0f, turned[100, 100].alpha)

        wide.resize(IntSize(400, 200))
        val after = picture(wide, 400, 200)
        assertTrue((0 until 400).all { x -> (0 until 200).all { y -> before[x, y] == after[x, y] } })
        assertEquals(Size(400f, 200f), wide.pageSize)
    }

    @Test
    fun `an untouched page takes the shape of the screen`() {
        state.resize(IntSize(SIZE * 2, SIZE))
        assertEquals(Size(SIZE * 2f, SIZE.toFloat()), state.pageSize)

        line(y = 100f)
        state.undo()
        // What was undone can come back, so the page has to stay.
        state.resize(IntSize(SIZE, SIZE))
        assertEquals(Size(SIZE * 2f, SIZE.toFloat()), state.pageSize)
    }

    @Test
    fun `older drawings open with everything visible`() {
        val far = Stroke(DrawingTool.PENCIL, Color.Black, 10f, listOf(StrokePoint(20f, 20f), StrokePoint(900f, 500f)))
        state.open(listOf(far), page = null)

        assertTrue(state.pageSize.width > 900f && state.pageSize.height > 500f)
        val end = state.transform.toView(Offset(900f, 500f))
        assertEquals(1f, pixelAt(end.x.toInt(), end.y.toInt()).alpha, absoluteTolerance = 0.3f)
    }

    @Test
    fun `zooming keeps the place under the fingers and the page in view`() {
        line(y = 100f)
        val fingers = Offset(150f, 60f)
        val place = state.transform.toPage(fingers)

        state.zoomBy(3f, fingers)
        assertEquals(place.x, state.transform.toPage(fingers).x, absoluteTolerance = 0.01f)
        assertTrue(state.isZoomed)
        // Stretched at first and drawn again afterwards, but in the same place.
        val onLine = state.transform.toView(Offset(120f, 100f))
        assertEquals(1f, pixelAt(onLine.x.toInt(), onLine.y.toInt()).alpha)
        state.sharpen()
        assertEquals(1f, pixelAt(onLine.x.toInt(), onLine.y.toInt()).alpha)

        // Far too much in every direction.
        state.zoomBy(1f, fingers, pan = Offset(9_000f, -9_000f))
        assertEquals(0f, state.transform.toPage(Offset.Zero).x)
        assertEquals(SIZE.toFloat(), state.transform.toPage(Offset(0f, SIZE.toFloat())).y, absoluteTolerance = 0.01f)

        state.zoomBy(0.001f, fingers)
        assertEquals(PageTransform(), state.transform)
        assertFalse(state.isZoomed)
    }

    @Test
    fun `strokes drawn while zoomed land where they were drawn`() {
        state.zoomBy(2f, Offset(100f, 100f))
        state.sharpen()
        val from = state.transform.toPage(Offset(40f, 100f))
        val to = state.transform.toPage(Offset(160f, 100f))
        state.width = 6f
        state.start(StrokePoint(from.x, from.y))
        state.extend(StrokePoint(to.x, to.y))
        state.finish()

        assertEquals(1f, pixelAt(100, 100).alpha)
        state.showWholePage()
        assertEquals(1f, pixelAt(100, 100).alpha)
        assertEquals(0f, pixelAt(45, 100).alpha)
    }

    private fun picture(state: DrawingState, width: Int, height: Int) =
        ImageBitmap(width, height).also { state.draw(Canvas(it)) }.toPixelMap()

    @Test
    fun `a layer shows the stroke until the drawing does`() {
        val layer = FakeLayer(showsPressure = true)
        state.start(StrokePoint(20f, 100f, 0.5f), layer)
        state.extend(StrokePoint(180f, 100f, 0.5f))
        state.showLive()

        assertEquals(listOf("show 2"), layer.calls)
        assertEquals(0f, pixelAt(100, 100).alpha)

        state.finish()
        assertEquals(listOf("show 2", "hide"), layer.calls)
        assertEquals(1f, pixelAt(100, 100).alpha)
        assertEquals(setOf(0.5f), state.strokes.single().points.map { it.pressure }.toSet())
    }

    @Test
    fun `strokes keep an even width when the layer shows no pressure`() {
        state.start(StrokePoint(20f, 100f, 0.1f), FakeLayer(showsPressure = false))
        state.extend(StrokePoint(180f, 100f, 0.6f))
        state.finish()

        assertEquals(setOf(1f), state.strokes.single().points.map { it.pressure }.toSet())
    }

    @Test
    fun `a see-through pencil has the same strength everywhere`() {
        state.opacity = 0.5f
        val points = curve()
        state.tool = DrawingTool.PENCIL
        state.width = 10f
        state.start(points.first())
        points.drop(1).forEach(state::extend)
        val live = pixels()
        assertEquals(0.5f, live.maxOf { it.alpha }, 0.01f)

        state.finish()
        assertEquals(live, pixels())
        assertEquals(0.5f, state.strokes.single().opacity)
    }

    @Test
    fun `an eraser only changes its own layer`() {
        line(y = 100f)
        state.layer = 1
        state.color = Color.Red
        line(y = 100f)
        assertEquals(Color.Red, pixelAt(100, 100))

        // Also while the eraser is still moving.
        state.tool = DrawingTool.ERASER
        state.width = 30f
        state.start(StrokePoint(20f, 100f))
        state.extend(StrokePoint(180f, 100f))
        assertEquals(Color.Black, pixelAt(100, 100))
        state.finish()
        assertEquals(Color.Black, pixelAt(100, 100))

        eraseStrokes(StrokePoint(100f, 80f), StrokePoint(100f, 120f))
        assertEquals(Color.Black, pixelAt(100, 100))
        state.undo()
        assertEquals(Color.Red, pixelAt(100, 100))
    }

    @Test
    fun `lower layers stay below while drawing`() {
        state.layer = 1
        state.color = Color.Red
        line(y = 100f)
        state.layer = 0
        state.color = Color.Black

        val live = FakeLayer(showsPressure = true)
        state.tool = DrawingTool.PENCIL
        state.start(StrokePoint(20f, 100f), live)
        state.extend(StrokePoint(180f, 100f))
        state.showLive()
        assertEquals(emptyList(), live.calls)
        assertEquals(Color.Red, pixelAt(100, 100))
        state.finish()
        assertEquals(Color.Red, pixelAt(100, 100))

        // Nothing visible lies above any more.
        state.setLayerVisible(1, false)
        state.start(StrokePoint(20f, 50f), live)
        state.extend(StrokePoint(180f, 50f))
        state.showLive()
        assertEquals(listOf("show 2"), live.calls)
        state.finish()
        assertEquals(Color.Black, pixelAt(100, 100))
    }

    @Test
    fun `hidden layers keep their strokes and show again when they change`() {
        line(y = 50f)
        state.layer = 2
        line(y = 100f)
        val changes = state.changeCount

        state.setLayerVisible(2, false)
        assertEquals(0f, pixelAt(100, 100).alpha)
        assertEquals(2, state.strokes.size)
        assertTrue(state.changeCount > changes)

        state.undo()
        state.redo()
        assertEquals(1f, pixelAt(100, 100).alpha)

        state.setLayerVisible(2, false)
        line(y = 150f)
        assertEquals(emptySet(), state.hiddenLayers)

        state.setLayerVisible(0, false)
        eraseStrokes(StrokePoint(100f, 80f), StrokePoint(100f, 120f))
        state.undo()
        assertEquals(setOf(0), state.hiddenLayers)
        state.clear()
        assertEquals(0, state.layer)
        state.undo()
        assertEquals(1f, pixelAt(100, 50).alpha)
    }

    @Test
    fun `layers survive turning the screen and opening again`() {
        line(y = 100f)
        state.layer = 1
        state.color = Color.Red
        state.opacity = 0.5f
        line(y = 100f)
        state.setLayerVisible(0, false)
        val before = pixels()

        state.resize(IntSize(SIZE, SIZE / 2))
        state.resize(IntSize(SIZE, SIZE))
        assertEquals(before, pixels())

        val opened = DrawingState().apply { resize(IntSize(SIZE, SIZE)) }
        opened.open(state.strokes.toList(), state.pageSize, state.hiddenLayers)
        assertEquals(1, opened.layer)
        val picture = picture(opened, SIZE, SIZE)
        assertEquals(before, List(SIZE * SIZE) { picture[it % SIZE, it / SIZE] })
    }

    @Test
    fun `erasers never use the layer`() {
        val layer = FakeLayer(showsPressure = true)
        listOf(DrawingTool.ERASER, DrawingTool.STROKE_ERASER).forEach { tool ->
            state.tool = tool
            state.start(StrokePoint(20f, 100f), layer)
            state.showLive()
            state.finish()
        }
        assertEquals(emptyList(), layer.calls)
    }

    private class FakeLayer(override val showsPressure: Boolean) : LiveLayer {
        val calls = mutableListOf<String>()
        override val inputModifier = Modifier

        @Composable
        override fun Content(modifier: Modifier) = Unit

        override fun show(stroke: Stroke, stablePoints: Int, measuredPoints: List<StrokePoint>) {
            calls += "show ${stroke.points.size}"
        }

        override fun hide() {
            calls += "hide"
        }
    }

    private fun eraseStrokes(vararg points: StrokePoint) {
        state.tool = DrawingTool.STROKE_ERASER
        state.width = 6f
        state.start(points.first())
        points.drop(1).forEach(state::extend)
        state.finish()
    }

    private fun line(y: Float, tool: DrawingTool = DrawingTool.PENCIL, width: Float = 6f) {
        state.tool = tool
        state.width = width
        state.start(StrokePoint(20f, y))
        (1..8).forEach { state.extend(StrokePoint(20f + it * 20, y)) }
        state.finish()
    }

    /** Longer than the part that is kept outside the picture. */
    private fun curve() = List(400) {
        val angle = it / 20.0
        StrokePoint(
            x = (100 + 70 * kotlin.math.cos(angle)).toFloat(),
            y = (100 + 60 * kotlin.math.sin(angle * 1.3)).toFloat(),
            pressure = (it % 50) / 50f,
        )
    }

    private fun image() = ImageBitmap(SIZE, SIZE).also { state.draw(Canvas(it)) }

    private fun pixelAt(x: Int, y: Int) = image().toPixelMap()[x, y]

    private fun pixels(): List<Color> = image().toPixelMap().let { map ->
        List(SIZE * SIZE) { map[it % SIZE, it / SIZE] }
    }

    /** Smoothed edges may differ slightly where segments meet. */
    private fun assertClose(expected: List<Color>, actual: List<Color>, name: String) {
        val different = expected.zip(actual).count { (first, second) -> kotlin.math.abs(first.alpha - second.alpha) > 0.15f }
        assertTrue(different < SIZE * SIZE / 1_000, "$name: $different pixels differ")
    }

    private companion object {
        const val SIZE = 200
    }
}
