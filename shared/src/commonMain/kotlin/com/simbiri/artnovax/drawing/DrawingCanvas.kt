package com.simbiri.artnovax.drawing

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.pow

internal val PAPER = Color(0xFFFFFDFA)

/**
 * A page to draw on with a stylus, mouse, or one finger.
 *
 * Two fingers zoom and move the page, as does the wheel of a mouse. A stylus
 * always wins: when one touches down, a stroke started by a finger or palm is
 * dropped.
 *
 * The [pen] should be one of [availablePens].
 */
@Composable
fun DrawingCanvas(
    state: DrawingState,
    modifier: Modifier = Modifier,
    pen: Pen = availablePens.first(),
    outline: Outline? = null,
) {
    val liveLayer = rememberLiveLayer(pen)

    // The current stroke would stay on a layer that is no longer used.
    DisposableEffect(state, liveLayer) { onDispose(state::cancel) }

    Box(
        modifier
            .onSizeChanged(state::resize)
            .then(liveLayer?.inputModifier ?: Modifier)
            .pointerInput(state) { awaitPointerEventScope { while (true) zoomWithWheel(state) } }
            .pointerInput(state, liveLayer) { awaitEachGesture { drawOrZoom(state, liveLayer) } }
            .drawBehind {
                val page = state.pageArea()
                drawRect(PAPER, page.topLeft, page.size)
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // The eraser needs a layer of its own.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawBehind { state.draw(drawContext.canvas) },
        )
        // A stroke that is just being drawn may cover the lines until it is finished.
        if (outline != null) Box(Modifier.fillMaxSize().drawBehind { outline.draw(this, state.pageArea()) })
        liveLayer?.Content(Modifier.fillMaxSize())
    }
}

private suspend fun AwaitPointerEventScope.drawOrZoom(
    state: DrawingState,
    liveLayer: LiveLayer?,
) {
    var pointer = awaitFirstDown(requireUnconsumed = false)
    val startMillis = pointer.uptimeMillis
    state.startWith(pointer, liveLayer)

    while (true) {
        val event = awaitPointerEvent()
        val stylus = event.changes.find { it.type == PointerType.Stylus && it.changedToDown() }

        if (stylus != null && pointer.type == PointerType.Touch) {
            state.cancel()
            state.startWith(stylus, liveLayer)
            pointer = stylus
            continue
        }

        // Later, a second finger is more likely the other hand on the screen.
        val isBeginning = event.changes.first().uptimeMillis - startMillis < SECOND_FINGER_MILLIS
        if (pointer.type == PointerType.Touch && isBeginning && event.fingers() >= 2) {
            state.cancel()
            return zoomWithFingers(state)
        }

        val change = event.changes.find { it.id == pointer.id } ?: return state.cancel()
        change.consume()

        if (!change.pressed) return state.finish()
        state.extendWith(change)
    }
}

/** Until all fingers are lifted, so that the last one does not draw. */
private suspend fun AwaitPointerEventScope.zoomWithFingers(
    state: DrawingState,
) {
    do {
        val event = awaitPointerEvent()
        if (event.fingers() >= 2) {
            val center = event.calculateCentroid()
            if (center != Offset.Unspecified) state.zoomBy(event.calculateZoom(), center, event.calculatePan())
        }
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
    state.sharpen()
}

private suspend fun AwaitPointerEventScope.zoomWithWheel(
    state: DrawingState,
) {
    val event = awaitPointerEvent()
    if (event.type != PointerEventType.Scroll) return
    val change = event.changes.first()

    state.zoomBy(WHEEL_ZOOM.pow(-change.scrollDelta.y), change.position)
    state.sharpen()
    change.consume()
}

private fun PointerEvent.fingers(): Int = changes.count { it.pressed && it.type == PointerType.Touch }

private fun DrawingState.startWith(
    change: PointerInputChange,
    liveLayer: LiveLayer?,
) {
    start(pointAt(change.position, change.pressure), liveLayer, change.uptimeMillis)
    showLive()
    change.consume()
}

/**
 * Screens report several positions per frame together. Using all of them keeps
 * fast curves round. They arrive with one pressure for all.
 */
private fun DrawingState.extendWith(
    change: PointerInputChange,
) {
    change.historical.forEach { extend(pointAt(it.position, change.pressure), it.uptimeMillis) }
    extend(pointAt(change.position, change.pressure), change.uptimeMillis)
    showLive()
}

private fun DrawingState.pointAt(
    position: Offset,
    pressure: Float,
): StrokePoint {
    val onPage = transform.toPage(position)
    return StrokePoint(onPage.x, onPage.y, pressure.coerceIn(0f, 1f))
}

private const val SECOND_FINGER_MILLIS = 300L
private const val WHEEL_ZOOM = 1.15f
