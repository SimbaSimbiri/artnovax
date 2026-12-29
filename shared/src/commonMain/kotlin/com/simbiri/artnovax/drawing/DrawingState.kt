package com.simbiri.artnovax.drawing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * A drawing with undo and redo.
 *
 * Finished strokes are kept twice: as data, and drawn into one picture. While
 * the user draws, only the current stroke is drawn on top of that picture, so
 * the cost of a frame does not grow with the drawing.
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

    private var picture: ImageBitmap? = null
    private var pictureCanvas: Canvas? = null
    private var active: Stroke? = null
    private val smoother = StrokeSmoother()
    private var pointsInPicture = 0
    private var removal: Removal? = null

    /** Shows the current stroke instead of Compose while this is set. */
    private var liveLayer: LiveLayer? = null

    /** Changes whenever something visible changed. */
    private var revision by mutableIntStateOf(0)

    fun resize(
        size: IntSize,
    ) {
        val current = picture
        if (size.width <= 0 || size.height <= 0 || (current?.width == size.width && current.height == size.height)) return

        picture = ImageBitmap(size.width, size.height).also { pictureCanvas = Canvas(it) }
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
        if (liveLayer != null) return

        // Long pencil strokes move into the picture bit by bit.
        val finishedPoints = smoother.stablePoints - 1
        if (stroke.tool == DrawingTool.PENCIL && finishedPoints - pointsInPicture >= MAX_LIVE_POINTS) {
            pictureCanvas?.let { renderer.drawSegments(it, stroke, pointsInPicture, finishedPoints) }
            pointsInPicture = finishedPoints
        }
        revision++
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
        liveLayer?.show(stroke, smoother.stablePoints, smoother.measuredPoints)
    }

    fun finish() {
        removal?.let { finishRemoval(it) }
        val stroke = active ?: return
        pictureCanvas?.let { renderer.draw(it, stroke, pointsInPicture) }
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
                pictureCanvas?.let { renderer.draw(it, change.stroke) }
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

    /** Opens a saved drawing. Its strokes can be undone one by one. */
    fun open(
        strokes: List<Stroke>,
    ) {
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

        picture?.let { canvas.drawImage(it, Offset.Zero, picturePaint) }
        if (liveLayer == null) active?.let { renderer.draw(canvas, it, pointsInPicture) }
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
            finished.forEach { renderer.draw(canvas, it) }
        }
        changed()
    }

    private fun endActive() {
        liveLayer?.hide()
        liveLayer = null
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
