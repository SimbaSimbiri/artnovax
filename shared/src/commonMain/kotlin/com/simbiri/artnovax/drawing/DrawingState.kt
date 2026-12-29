package com.simbiri.artnovax.drawing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * A drawing with undo and redo.
 *
 * Finished strokes are kept twice: as data, and drawn into one picture. While
 * the user draws, only the current stroke is drawn on top of that picture, so
 * the cost of a frame does not grow with the drawing.
 *
 * All positions are on the page, which has a fixed size. How the page appears
 * on the screen is up to [pageView].
 */
class DrawingState {
    private var selectedTool by mutableStateOf(DrawingTool.PENCIL)
    private var lastBrush = DrawingTool.PENCIL

    var tool: DrawingTool
        get() = selectedTool
        set(value) {
            if (!value.isEraser) lastBrush = value
            selectedTool = value
        }
    var color by mutableStateOf(Color.Black)
    var width by mutableStateOf(8f)

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    var isEmpty by mutableStateOf(true)
        private set

    val strokes: List<Stroke> get() = finished

    /** Grows with every change of [strokes], and never while a stroke is drawn. */
    var changeCount by mutableIntStateOf(0)
        private set

    private val finished = mutableListOf<Stroke>()
    private val changes = mutableListOf<Change>()
    private val undone = mutableListOf<Change>()
    private val renderer = StrokeRenderer()
    private val picturePaint = Paint()
    private val clearPaint = Paint().apply { blendMode = BlendMode.Clear }

    private val pageView = PageView()

    /** True while the user looks at only a part of the page. */
    var isZoomed by mutableStateOf(false)
        private set

    /** The picture has the size of the view and shows the page as it was then. */
    private var picture: ImageBitmap? = null
    private var pictureTransform = PageTransform()
    private var pictureCanvas: Canvas? = null
    private var active: Stroke? = null
    private val smoother = StrokeSmoother()
    private var pointsInPicture = 0
    private val pointsInView = PointsInView()
    private val measuredInView = PointsInView()
    private var removal: Removal? = null

    /** Shows the current stroke instead of Compose while this is set. */
    private var liveLayer: LiveLayer? = null

    /** Changes whenever something visible changed. */
    private var revision by mutableIntStateOf(0)

    /** Zero until the drawing was visible for the first time. */
    val pageSize: Size get() = pageView.page
    internal val transform: PageTransform get() = pageView.transform

    /**
     * Fits the page into new space on the screen. An untouched page takes the
     * shape of that space.
     */
    fun resize(
        size: IntSize,
    ) {
        val current = picture
        if (size.width <= 0 || size.height <= 0 || (current?.width == size.width && current.height == size.height)) return

        cancel()
        pageView.changeView(size.toSize())
        if (pageView.page == Size.Zero || (isEmpty && !canUndo && !canRedo)) pageView.changePage(size.toSize())
        picture = ImageBitmap(size.width, size.height).also { pictureCanvas = Canvas(it) }
        redrawPicture()
    }

    /** Until [sharpen] is called, the picture is only stretched. */
    internal fun zoomBy(
        factor: Float,
        center: Offset,
        pan: Offset = Offset.Zero,
    ) {
        pageView.zoomBy(factor, center, pan)
        isZoomed = pageView.zoom > 1f
        revision++
    }

    /** Draws the picture again for the current zoom. */
    internal fun sharpen() {
        if (pictureTransform != transform) redrawPicture()
    }

    fun showWholePage() {
        pageView.showAll()
        redrawPicture()
    }

    /**
     * Selects a tool, or puts it away when it is already selected: an eraser
     * gives way to the brush used before, and a brush to the pencil.
     */
    fun toggle(
        choice: DrawingTool,
    ) {
        tool = when {
            tool != choice -> choice
            choice.isEraser -> lastBrush
            else -> DrawingTool.PENCIL
        }
    }

    fun start(
        point: StrokePoint,
    ) = start(point, layer = null)

    internal fun start(
        point: StrokePoint,
        layer: LiveLayer?,
        timeMillis: Long? = null,
    ) {
        finish()
        if (tool == DrawingTool.STROKE_ERASER) {
            removal = Removal(finished.toList(), point)
            removeStrokesAt(point)
            return
        }

        // Erasing changes the drawing itself, which a layer above it cannot show.
        liveLayer = layer.takeIf { tool != DrawingTool.ERASER }
        smoother.start(width)
        addPoint(point, timeMillis)
        active = Stroke(tool, color, width, smoother.points)
        pointsInPicture = 0
        revision++
    }

    /** The time lets fast strokes become smoother. */
    fun extend(
        point: StrokePoint,
        timeMillis: Long? = null,
    ) {
        if (removal != null) return removeStrokesUntil(point)
        val stroke = active ?: return
        addPoint(point, timeMillis)

        // Long pencil strokes move into the picture bit by bit, so that
        // finishing them does not take long. A layer above hides this.
        val finishedPoints = smoother.stablePoints - 1
        if (stroke.tool == DrawingTool.PENCIL && finishedPoints - pointsInPicture >= MAX_LIVE_POINTS) {
            drawInPicture { renderer.drawSegments(it, stroke, pointsInPicture, finishedPoints) }
            pointsInPicture = finishedPoints
        }
        if (liveLayer == null) revision++
    }

    /** Keeps the width that the user sees while drawing. */
    private fun addPoint(
        point: StrokePoint,
        timeMillis: Long?,
    ) {
        smoother.add(if (liveLayer?.showsPressure == false) point.copy(pressure = 1f) else point, timeMillis)
    }

    /** Shows the points added so far when a [LiveLayer] is in use. */
    internal fun showLive() {
        val stroke = active ?: return
        val layer = liveLayer ?: return

        // Layers know nothing about the page, only about the screen.
        layer.show(
            stroke = stroke.copy(width = stroke.width * transform.scale, points = pointsInView.update(smoother.points)),
            stablePoints = smoother.stablePoints,
            measuredPoints = measuredInView.update(smoother.measuredPoints),
        )
        pointsInView.stable = smoother.stablePoints
        measuredInView.stable = smoother.measuredPoints.size
    }

    /** Converts only what is new, because strokes can have many thousand points. */
    private inner class PointsInView {
        private val converted = ArrayList<StrokePoint>()
        var stable = 0

        fun update(
            points: List<StrokePoint>,
        ): List<StrokePoint> {
            while (converted.size > stable) converted.removeAt(converted.lastIndex)
            for (index in converted.size until points.size) {
                val point = points[index]
                val position = transform.toView(Offset(point.x, point.y))
                converted += StrokePoint(position.x, position.y, point.pressure)
            }
            return converted
        }

        fun clear() {
            converted.clear()
            stable = 0
        }
    }

    fun finish() {
        removal?.let { finishRemoval(it) }
        val stroke = active ?: return
        drawInPicture { renderer.draw(it, stroke, pointsInPicture) }
        val complete = stroke.copy(points = smoother.points.toList())
        finished += complete
        changes += Change.Added(complete)
        undone.clear()
        changeCount++
        endActive()
        changed()
    }

    /** Forgets the current stroke, for example when it was a resting palm. */
    fun cancel() {
        removal?.let {
            removal = null
            replaceStrokes(it.before)
        }
        if (active == null) return
        val isPartlyInPicture = pointsInPicture > 0
        endActive()
        if (isPartlyInPicture) redrawPicture() else changed()
    }

    fun undo() {
        cancel()
        val change = changes.removeLastOrNull() ?: return
        undone += change
        changeCount++

        when (change) {
            is Change.Added -> {
                finished.removeAt(finished.lastIndex)
                redrawPicture()
            }
            is Change.Removed -> replaceStrokes(change.before)
        }
    }

    fun redo() {
        cancel()
        val change = undone.removeLastOrNull() ?: return
        changes += change
        changeCount++

        when (change) {
            is Change.Added -> {
                finished += change.stroke
                drawInPicture { renderer.draw(it, change.stroke) }
                changed()
            }
            is Change.Removed -> replaceStrokes(change.after)
        }
    }

    fun clear() {
        cancel()
        if (finished.isEmpty()) return
        changes += Change.Removed(finished.toList(), emptyList())
        undone.clear()
        changeCount++
        replaceStrokes(emptyList())
    }

    /**
     * Opens a saved drawing. Its strokes can be undone one by one. Without a
     * [page] everything that was drawn becomes visible.
     */
    fun open(
        strokes: List<Stroke>,
        page: Size?,
    ) {
        pageView.changePage(page ?: pageAround(strokes))
        endActive()
        removal = null
        changes.clear()
        undone.clear()
        strokes.mapTo(changes) { Change.Added(it) }
        replaceStrokes(strokes)
    }

    /**
     * Must be called on a canvas with its own layer, because the eraser
     * removes everything drawn below it.
     */
    fun draw(
        canvas: Canvas,
    ) {
        // Reading the revision makes Compose draw again after each change.
        @Suppress("UNUSED_EXPRESSION")
        revision

        picture?.let { drawPicture(canvas, it) }
        if (liveLayer == null) active?.let { stroke ->
            onPage(canvas) { renderer.draw(canvas, stroke, pointsInPicture) }
        }
    }

    /** Where the page is on the screen now, for drawing the paper. */
    internal fun pageArea(): Rect {
        @Suppress("UNUSED_EXPRESSION")
        revision
        return Rect(transform.offset, pageSize * transform.scale)
    }

    private fun drawPicture(
        canvas: Canvas,
        picture: ImageBitmap,
    ) {
        val stretch = transform.scale / pictureTransform.scale
        val offset = transform.offset - pictureTransform.offset * stretch

        canvas.save()
        canvas.translate(offset.x, offset.y)
        canvas.scale(stretch, stretch)
        canvas.drawImage(picture, Offset.Zero, picturePaint)
        canvas.restore()
    }

    private fun drawInPicture(
        draw: (Canvas) -> Unit,
    ) {
        val canvas = pictureCanvas ?: return
        // The user may start to draw while a zoom is still settling.
        if (pictureTransform != transform) redrawPicture()
        onPage(canvas) { draw(canvas) }
    }

    /** Lets [draw] use positions on the page, and nothing outside of it. */
    private fun onPage(
        canvas: Canvas,
        draw: () -> Unit,
    ) {
        canvas.save()
        canvas.translate(transform.offset.x, transform.offset.y)
        canvas.scale(transform.scale, transform.scale)
        canvas.clipRect(0f, 0f, pageSize.width, pageSize.height)
        draw()
        canvas.restore()
    }

    /** Drawings from before pages existed do not know their size. */
    private fun pageAround(
        strokes: List<Stroke>,
    ): Size {
        val drawn = strokes.filter { !it.tool.isEraser }
        return Size(
            width = maxOf(pageView.view.width, drawn.maxOfOrNull { it.bounds.right + it.width } ?: 0f),
            height = maxOf(pageView.view.height, drawn.maxOfOrNull { it.bounds.bottom + it.width } ?: 0f),
        )
    }

    /** Checks the whole way, because a fast pen jumps over thin strokes. */
    private fun removeStrokesUntil(
        point: StrokePoint,
    ) {
        val current = removal ?: return
        val from = current.position
        val steps = ceil(hypot(point.x - from.x, point.y - from.y) / eraserRadius()).toInt().coerceAtLeast(1)

        for (step in 1..steps) {
            val part = step / steps.toFloat()
            removeStrokesAt(StrokePoint(from.x + (point.x - from.x) * part, from.y + (point.y - from.y) * part))
        }
        current.position = point
    }

    private fun removeStrokesAt(
        point: StrokePoint,
    ) {
        val touched = visibleStrokesAt(finished, point.x, point.y, eraserRadius())
        if (touched.isEmpty()) return

        touched.asReversed().forEach(finished::removeAt)
        redrawPicture()
    }

    private fun finishRemoval(
        current: Removal,
    ) {
        removal = null
        if (finished.size == current.before.size) return
        changes += Change.Removed(current.before, finished.toList())
        changeCount++
        undone.clear()
        changed()
    }

    private fun replaceStrokes(
        strokes: List<Stroke>,
    ) {
        finished.clear()
        finished += strokes
        redrawPicture()
    }

    private fun eraserRadius(): Float = maxOf(width / 2, MIN_ERASER_RADIUS)

    private fun redrawPicture() {
        val current = picture
        val canvas = pictureCanvas
        if (current != null && canvas != null) {
            canvas.drawRect(0f, 0f, current.width.toFloat(), current.height.toFloat(), clearPaint)
            pictureTransform = transform
            onPage(canvas) { finished.forEach { renderer.draw(canvas, it) } }
        }
        isZoomed = pageView.zoom > 1f
        changed()
    }

    private fun endActive() {
        liveLayer?.hide()
        liveLayer = null
        pointsInView.clear()
        measuredInView.clear()
        active = null
        pointsInPicture = 0
    }

    private fun changed() {
        isEmpty = finished.isEmpty()
        canUndo = changes.isNotEmpty()
        canRedo = undone.isNotEmpty()
        revision++
    }

    private companion object {
        const val MAX_LIVE_POINTS = 256

        /** Hitting a thin line exactly would be hard. */
        const val MIN_ERASER_RADIUS = 10f
    }

    /** One step of undo and redo. */
    private sealed interface Change {
        class Added(val stroke: Stroke) : Change

        class Removed(val before: List<Stroke>, val after: List<Stroke>) : Change
    }

    /** One movement of the stroke eraser, which counts as one step. */
    private class Removal(
        val before: List<Stroke>,
        var position: StrokePoint,
    )
}
