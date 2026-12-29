package com.simbiri.artnovax.drawing

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.graphics.lowlatency.LowLatencyCanvasView
import androidx.input.motionprediction.MotionEventPredictor
import java.util.concurrent.atomic.AtomicBoolean
import android.graphics.Canvas as AndroidCanvas

@Composable
internal actual fun rememberLiveLayer(): LiveLayer? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null

    val context = LocalContext.current
    val inputView = LocalView.current
    return remember(context, inputView) { FrontBufferLayer(context, inputView) }
}

/**
 * Draws straight into the picture that the screen is showing instead of
 * waiting for the next frames, and continues the stroke to where the pen
 * will probably be by then.
 */
@RequiresApi(Build.VERSION_CODES.Q)
private class FrontBufferLayer(
    context: Context,
    private val inputView: android.view.View,
) : LiveLayer {
    private val view = LowLatencyCanvasView(context)
    private val predictor = MotionEventPredictor.newInstance(inputView)

    /** Only used on the drawing thread of the view. */
    private val painter = LiveStrokePainter()

    @Volatile
    private var latest: LiveStroke? = null
    private val isDrawRequested = AtomicBoolean(false)

    private var strokeId = 0
    private var isShown = false
    private var toolType = MotionEvent.TOOL_TYPE_UNKNOWN

    /** Where the canvas is, because Android reports positions on the whole screen of the app. */
    private var origin = Offset.Zero

    init {
        view.translationX = HIDDEN
        view.setRenderCallback(object : LowLatencyCanvasView.Callback {
            override fun onRedrawRequested(canvas: AndroidCanvas, width: Int, height: Int) = draw(canvas, width, height)

            override fun onDrawFrontBufferedLayer(canvas: AndroidCanvas, width: Int, height: Int) =
                draw(canvas, width, height)
        })
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override val inputModifier = Modifier.onGloballyPositioned { origin = it.positionInRoot() }.motionEventSpy { event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            // Otherwise Android collects the input until the next frame.
            inputView.requestUnbufferedDispatch(event)
        }
        toolType = event.getToolType(event.actionIndex)
        predictor.record(event)
    }

    @Composable
    override fun Content(modifier: Modifier) {
        FastestRefreshRate()
        AndroidView(factory = { view }, modifier = modifier)
    }

    override fun show(stroke: Stroke) {
        if (!isShown) {
            isShown = true
            strokeId++
            view.translationX = 0f
        }
        val measured = stroke.points.toList()
        latest = LiveStroke(strokeId, stroke.copy(points = measured + predictedPoints()), measured.size)
        requestDraw()
    }

    override fun hide() {
        if (!isShown) return
        isShown = false
        // Moves away in the same frame in which Compose shows the stroke.
        view.translationX = HIDDEN

        val hidden = strokeId
        afterFrames(FRAMES_UNTIL_HIDDEN) {
            if (!isShown && strokeId == hidden) {
                latest = null
                requestDraw()
            }
        }
    }

    private fun predictedPoints(): List<StrokePoint> {
        val event = predictor.predict() ?: return emptyList()
        val pointer = (0 until event.pointerCount).find { event.getToolType(it) == toolType }

        val points = if (pointer == null) {
            emptyList()
        } else {
            (0 until event.historySize).map {
                pointAt(
                    event.getHistoricalX(pointer, it),
                    event.getHistoricalY(pointer, it),
                    event.getHistoricalPressure(pointer, it),
                )
            } + pointAt(event.getX(pointer), event.getY(pointer), event.getPressure(pointer))
        }
        event.recycle()
        return points
    }

    private fun pointAt(
        x: Float,
        y: Float,
        pressure: Float,
    ) = StrokePoint(x - origin.x, y - origin.y, pressure.coerceIn(0f, 1f))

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

    private fun afterFrames(
        count: Int,
        action: () -> Unit,
    ) {
        Choreographer.getInstance().postFrameCallback {
            if (count == 1) action() else afterFrames(count - 1, action)
        }
    }

    private companion object {
        /** Farther than any screen is wide. */
        const val HIDDEN = 100_000f
        const val FRAMES_UNTIL_HIDDEN = 3
    }
}

/**
 * Asks for the fastest mode of the screen while it is used. Android would
 * slow the screen down, because it does not count strokes as movement.
 */
@Composable
private fun FastestRefreshRate() {
    val context = LocalContext.current

    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val display = window?.decorView?.display
        val current = display?.mode
        val fastest = display?.supportedModes
            ?.filter { it.physicalWidth == current?.physicalWidth && it.physicalHeight == current.physicalHeight }
            ?.maxByOrNull { it.refreshRate }
        val before = window?.attributes?.preferredDisplayModeId ?: 0

        if (fastest != null) window.preferDisplayMode(fastest.modeId)
        onDispose { if (fastest != null) window.preferDisplayMode(before) }
    }
}

private fun Window.preferDisplayMode(id: Int) {
    attributes = attributes.apply { preferredDisplayModeId = id }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
