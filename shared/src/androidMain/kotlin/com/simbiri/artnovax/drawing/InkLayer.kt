package com.simbiri.artnovax.drawing

import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.StrokeInput

/**
 * Shows the current stroke with Android Ink. Ink never finishes a stroke
 * here, because the drawing keeps the points itself.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class InkLayer(
    context: Context,
    inputView: View,
) : LiveLayer {
    private val input = PenInput(inputView)
    private val view = InProgressStrokesView(context).apply {
        translationX = HIDDEN_LAYER
        eagerInit()
    }

    private var current: InProgressStrokeId? = null
    private var isShown = false
    private var shownPoints = 0
    private var startMillis = 0L
    private var lastMillis = 0L

    override val inputModifier = input.modifier

    /** The pen of Ink only gets wider when the user presses very hard. */
    override val showsPressure = false

    @Composable
    override fun Content(modifier: Modifier) {
        FastestRefreshRate()
        AndroidView(factory = { view }, modifier = modifier)
    }

    /** Ink smooths the measured points itself. */
    override fun show(
        stroke: Stroke,
        stablePoints: Int,
        measuredPoints: List<StrokePoint>,
    ) {
        if (!isShown) start(stroke)
        val id = current ?: return
        val now = maxOf(input.eventMillis - startMillis, lastMillis)
        val prediction = input.predict()

        view.addToStroke(
            batchOf(measuredPoints, shownPoints, lastMillis, now),
            id,
            batchOf(
                points = listOf(measuredPoints.last()) + prediction.points,
                fromIndex = 1,
                fromMillis = now,
                toMillis = maxOf(prediction.untilMillis - startMillis, now),
            ),
        )
        shownPoints = measuredPoints.size
        lastMillis = now
    }

    private fun start(
        stroke: Stroke,
    ) {
        removeCurrent()
        isShown = true
        view.translationX = 0f
        startMillis = input.eventMillis
        lastMillis = 0
        shownPoints = 1

        val first = stroke.points.first()
        current = view.startStroke(
            StrokeInput.create(first.x, first.y, 0L, toolType()),
            brushFor(stroke),
        )
    }

    override fun hide() {
        if (!isShown) return
        isShown = false
        // Moves away in the same frame in which Compose shows the stroke.
        view.translationX = HIDDEN_LAYER

        val hidden = current
        afterHiding { if (current == hidden) removeCurrent() }
    }

    private fun removeCurrent() {
        current?.let { view.cancelStroke(it) }
        current = null
    }

    /**
     * Spreads the points evenly over the time in which they arrived. Ink does
     * not accept the same point twice.
     */
    private fun batchOf(
        points: List<StrokePoint>,
        fromIndex: Int,
        fromMillis: Long,
        toMillis: Long,
    ) = MutableStrokeInputBatch().apply {
        val count = points.size - fromIndex

        for (index in fromIndex until points.size) {
            val point = points[index]
            val before = points[index - 1]
            if (point.x == before.x && point.y == before.y) continue

            val time = fromMillis + (toMillis - fromMillis) * (index - fromIndex + 1) / count
            add(toolType(), point.x, point.y, time)
        }
    }

    private fun toolType(): InputToolType = when (input.toolType) {
        MotionEvent.TOOL_TYPE_STYLUS -> InputToolType.STYLUS
        MotionEvent.TOOL_TYPE_FINGER -> InputToolType.TOUCH
        MotionEvent.TOOL_TYPE_MOUSE -> InputToolType.MOUSE
        else -> InputToolType.UNKNOWN
    }

    private fun brushFor(
        stroke: Stroke,
    ): Brush {
        val isMarker = stroke.tool == DrawingTool.MARKER
        val color = stroke.color.copy(alpha = if (isMarker) MARKER_ALPHA * stroke.opacity else stroke.opacity)

        return Brush.createWithColorIntArgb(
            family = if (isMarker) StockBrushes.marker() else StockBrushes.pressurePen(),
            colorIntArgb = color.toArgb(),
            size = stroke.width,
            epsilon = SHAPE_PRECISION,
        )
    }

    private companion object {
        const val SHAPE_PRECISION = 0.1f
    }
}
