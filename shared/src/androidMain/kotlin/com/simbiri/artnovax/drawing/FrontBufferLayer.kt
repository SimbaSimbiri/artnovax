package com.simbiri.artnovax.drawing

import android.content.Context
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.viewinterop.AndroidView
import androidx.graphics.lowlatency.LowLatencyCanvasView
import java.util.concurrent.atomic.AtomicBoolean
import android.graphics.Canvas as AndroidCanvas

/**
 * Draws straight into the picture that the screen is showing instead of
 * waiting for the next frames, and continues the stroke to where the pen
 * will probably be by then.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class FrontBufferLayer(
    context: Context,
    inputView: View,
) : LiveLayer {
    private val view = LowLatencyCanvasView(context)
    private val input = PenInput(inputView)

    /** Only used on the drawing thread of the view. */
    private val painter = LiveStrokePainter()

    @Volatile
    private var latest: LiveStroke? = null
    private val isDrawRequested = AtomicBoolean(false)

    private var strokeId = 0
    private var isShown = false

    init {
        view.translationX = HIDDEN_LAYER
        view.setRenderCallback(object : LowLatencyCanvasView.Callback {
            override fun onRedrawRequested(canvas: AndroidCanvas, width: Int, height: Int) = draw(canvas, width, height)

            override fun onDrawFrontBufferedLayer(canvas: AndroidCanvas, width: Int, height: Int) =
                draw(canvas, width, height)
        })
    }

    override val inputModifier = input.modifier
    override val showsPressure = true

    @Composable
    override fun Content(modifier: Modifier) {
        FastestRefreshRate()
        AndroidView(factory = { view }, modifier = modifier)
    }

    override fun show(
        stroke: Stroke,
        stablePoints: Int,
        measuredPoints: List<StrokePoint>,
    ) {
        if (!isShown) {
            isShown = true
            strokeId++
            view.translationX = 0f
        }
        latest = LiveStroke(strokeId, stroke.copy(points = stroke.points + input.predict().points), stablePoints)
        requestDraw()
    }

    override fun hide() {
        if (!isShown) return
        isShown = false
        // Moves away in the same frame in which Compose shows the stroke.
        view.translationX = HIDDEN_LAYER

        val hidden = strokeId
        afterHiding {
            if (!isShown && strokeId == hidden) {
                latest = null
                requestDraw()
            }
        }
    }

    /** One waiting request is enough, because it draws the latest state. */
    private fun requestDraw() {
        if (isDrawRequested.compareAndSet(false, true)) view.renderFrontBufferedLayer()
    }

    private fun draw(
        canvas: AndroidCanvas,
        width: Int,
        height: Int,
    ) {
        isDrawRequested.set(false)
        painter.draw(Canvas(canvas), width, height, latest)
    }
}
