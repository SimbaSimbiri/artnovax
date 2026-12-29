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

/**
 * A drawing with undo and redo.
 *
 * Finished strokes are kept twice: as data, and drawn into one picture. While
 * the user draws, only the current stroke is drawn on top of that picture, so
 * the cost of a frame does not grow with the drawing.
 */
class DrawingState {
    var tool by mutableStateOf(DrawingTool.PENCIL)
    var color by mutableStateOf(Color.Black)
    var width by mutableStateOf(8f)

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    val strokes: List<Stroke> get() = finished

    private val finished = mutableListOf<Stroke>()
    private val undone = mutableListOf<Stroke>()
    private val renderer = StrokeRenderer()
    private val picturePaint = Paint()
    private val clearPaint = Paint().apply { blendMode = BlendMode.Clear }

    private var picture: ImageBitmap? = null
    private var pictureCanvas: Canvas? = null
    private var active: Stroke? = null
    private val activePoints = ArrayList<StrokePoint>()
    private var pointsInPicture = 0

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

    fun start(
        point: StrokePoint,
    ) {
        finish()
        activePoints += point
        active = Stroke(tool, color, width, activePoints)
        pointsInPicture = 0
        revision++
    }

    fun extend(
        point: StrokePoint,
    ) {
        val stroke = active ?: return
        activePoints += point

        // Long pencil strokes move into the picture bit by bit.
        val finishedPoints = activePoints.lastIndex
        if (stroke.tool == DrawingTool.PENCIL && finishedPoints - pointsInPicture >= MAX_LIVE_POINTS) {
            pictureCanvas?.let { renderer.drawSegments(it, stroke, pointsInPicture, finishedPoints) }
            pointsInPicture = finishedPoints
        }
        revision++
    }

    fun finish() {
        val stroke = active ?: return
        pictureCanvas?.let { renderer.draw(it, stroke, pointsInPicture) }
        finished += stroke.copy(points = activePoints.toList())
        undone.clear()
        endActive()
        changed()
    }

    /** Forgets the current stroke, for example when it was a resting palm. */
    fun cancel() {
        if (active == null) return
        val isPartlyInPicture = pointsInPicture > 0
        endActive()
        if (isPartlyInPicture) redrawPicture() else changed()
    }

    fun undo() {
        cancel()
        undone += finished.removeLastOrNull() ?: return
        redrawPicture()
    }

    fun redo() {
        cancel()
        val stroke = undone.removeLastOrNull() ?: return
        finished += stroke
        pictureCanvas?.let { renderer.draw(it, stroke) }
        changed()
    }

    fun clear() {
        endActive()
        finished.clear()
        undone.clear()
        redrawPicture()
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
        active?.let { renderer.draw(canvas, it, pointsInPicture) }
    }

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
        active = null
        activePoints.clear()
        pointsInPicture = 0
    }

    private fun changed() {
        canUndo = finished.isNotEmpty()
        canRedo = undone.isNotEmpty()
        revision++
    }

    private companion object {
        const val MAX_LIVE_POINTS = 256
    }
}
