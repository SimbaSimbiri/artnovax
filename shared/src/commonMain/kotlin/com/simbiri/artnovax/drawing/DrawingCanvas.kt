package com.simbiri.artnovax.drawing

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged

/**
 * Draws with a stylus, mouse, or one finger.
 *
 * A stylus always wins: when one touches down, a stroke started by a finger
 * or palm is dropped. [allowTouch] can turn drawing with fingers off.
 *
 * [onInput] receives every change that becomes part of the drawing.
 */
@Composable
fun DrawingCanvas(
    state: DrawingState,
    modifier: Modifier = Modifier,
    allowTouch: Boolean = true,
    onInput: (PointerInputChange) -> Unit = {},
) {
    val currentAllowTouch by rememberUpdatedState(allowTouch)
    val currentOnInput by rememberUpdatedState(onInput)

    Box(
        modifier
            .onSizeChanged(state::resize)
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.type == PointerType.Touch && !currentAllowTouch) return@awaitEachGesture

                    var pointer = down
                    state.start(down.toPoint())
                    currentOnInput(down)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val stylus = event.changes.find { it.type == PointerType.Stylus && it.changedToDown() }

                        if (stylus != null && pointer.type == PointerType.Touch) {
                            state.cancel()
                            state.start(stylus.toPoint())
                            pointer = stylus
                            currentOnInput(stylus)
                            stylus.consume()
                            continue
                        }

                        val change = event.changes.find { it.id == pointer.id }
                        if (change == null) {
                            state.cancel()
                            break
                        }

                        if (change.pressed) {
                            state.extendWith(change)
                            currentOnInput(change)
                            change.consume()
                        } else {
                            state.finish()
                            change.consume()
                            break
                        }
                    }
                }
            }
            // The eraser needs a layer of its own.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind { state.draw(drawContext.canvas) },
    )
}

/**
 * Screens report several positions per frame together. Using all of them keeps
 * fast curves round. They arrive with one pressure for all.
 */
private fun DrawingState.extendWith(
    change: PointerInputChange,
) {
    val pressure = change.pressure.coerceIn(0f, 1f)

    change.historical.forEach { extend(StrokePoint(it.position.x, it.position.y, pressure)) }
    extend(change.toPoint())
}

private fun PointerInputChange.toPoint() = StrokePoint(position.x, position.y, pressure.coerceIn(0f, 1f))
