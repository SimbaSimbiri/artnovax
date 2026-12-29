package com.simbiri.artnovax.drawing

import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.input.motionprediction.MotionEventPredictor

/**
 * Watches the input of the canvas and predicts where the pen will be.
 */
internal class PenInput(
    private val view: View,
) {
    class Prediction(
        val points: List<StrokePoint>,
        val untilMillis: Long,
    )

    var toolType = MotionEvent.TOOL_TYPE_UNKNOWN
        private set
    var eventMillis = 0L
        private set

    private val predictor = MotionEventPredictor.newInstance(view)

    /** Where the canvas is, because Android reports positions on the whole screen of the app. */
    private var origin = Offset.Zero

    @OptIn(ExperimentalComposeUiApi::class)
    val modifier = Modifier.onGloballyPositioned { origin = it.positionInRoot() }.motionEventSpy { event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            // Otherwise Android collects the input until the next frame.
            view.requestUnbufferedDispatch(event)
        }
        toolType = event.getToolType(event.actionIndex)
        eventMillis = event.eventTime
        predictor.record(event)
    }

    fun predict(): Prediction {
        val event = predictor.predict() ?: return Prediction(emptyList(), eventMillis)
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
        return Prediction(points, event.eventTime).also { event.recycle() }
    }

    private fun pointAt(
        x: Float,
        y: Float,
        pressure: Float,
    ) = StrokePoint(x - origin.x, y - origin.y, pressure.coerceIn(0f, 1f))
}
