package com.simbiri.artnovax.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.video_hide
import com.simbiri.artnovax.resources.video_larger
import com.simbiri.artnovax.resources.video_resize
import com.simbiri.artnovax.resources.video_smaller
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** What fits into a window. The [ratio] is that of width to height. */
class WindowShape(
    val ratio: Float,
    val minWidth: Float,

    /** How much of the available width it takes at first. */
    val firstShare: Float,
) {
    companion object {
        val VIDEO = WindowShape(WindowPlace.RATIO, WindowPlace.MIN_WIDTH, firstShare = 0.6f)
    }
}

/**
 * Where a video or picture floats and how wide it is, in dp. May not fit any more after
 * turning the screen, so [placeIn] is asked before showing it.
 */
class WindowPlace(
    left: Float = Float.MAX_VALUE,
    top: Float = 0f,
    width: Float = 0f,
) {
    /** The right edge until the user moves it. */
    var left by mutableFloatStateOf(left)
        private set
    var top by mutableFloatStateOf(top)
        private set

    /** 0 until the user changes it. */
    var width by mutableFloatStateOf(width)
        private set

    data class Place(val left: Float, val top: Float, val width: Float)

    fun placeIn(
        areaWidth: Float,
        areaHeight: Float,
        shape: WindowShape = WindowShape.VIDEO,
    ): Place {
        val largest = minOf(areaWidth, (areaHeight - BAR_HEIGHT) * shape.ratio).coerceAtLeast(1f)
        val smallest = minOf(shape.minWidth, largest)
        val width = (if (width == 0f) areaWidth * shape.firstShare else width).coerceIn(smallest, largest)

        return Place(
            left = left.coerceIn(0f, areaWidth - width),
            top = top.coerceIn(0f, (areaHeight - BAR_HEIGHT - width / shape.ratio).coerceAtLeast(0f)),
            width = width,
        )
    }

    /** Continues from what is visible, not from a position outside of the area. */
    fun moveBy(
        visible: Place,
        x: Float,
        y: Float,
    ) {
        left = visible.left + x
        top = visible.top + y
        width = visible.width
    }

    fun resizeTo(
        visible: Place,
        width: Float,
    ) {
        left = visible.left
        top = visible.top
        this.width = width.coerceAtLeast(1f)
    }

    companion object {
        const val BAR_HEIGHT = 48f
        const val RATIO = 16f / 9f
        const val STEP = 1.25f

        /** YouTube does not allow players less than 200 high. */
        const val MIN_WIDTH = 200f * RATIO
    }
}

/**
 * Lets the user keep something in sight while drawing around it. The bar moves
 * it, and with [isMovedByContent] everything else does too. All buttons are
 * below, because YouTube allows nothing on top of a video.
 */
@Composable
internal fun FloatingWindow(
    place: WindowPlace,
    onClose: () -> Unit,
    shape: WindowShape = WindowShape.VIDEO,
    closeLabel: StringResource = Res.string.video_hide,
    resizeLabel: StringResource = Res.string.video_resize,
    isMovedByContent: Boolean = false,
    content: @Composable (Modifier) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val visible = place.placeIn(maxWidth.value, maxHeight.value, shape)
    val current by rememberUpdatedState(visible)
    val currentShape by rememberUpdatedState(shape)
    val moving = Modifier.pointerInput(place) {
        detectDragGestures { change, drag ->
            change.consume()
            place.moveBy(current, drag.x.toDp().value, drag.y.toDp().value)
        }
    }

    Surface(
        modifier = Modifier.offset(visible.left.dp, visible.top.dp).width(visible.width.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp,
    ) {
        Column {
            val size = Modifier.fillMaxWidth().height((visible.width / shape.ratio).dp)
            content(if (isMovedByContent) size.then(moving) else size)
            Row(
                modifier = Modifier.fillMaxWidth().height(WindowPlace.BAR_HEIGHT.dp).then(moving),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(closeLabel))
                }
                // Small windows only have room for signs. The smallest needs no button to shrink.
                val hasWords = visible.width >= WORDS_WIDTH
                if (visible.width >= SIGNS_WIDTH) {
                    SizeButton(Res.string.video_smaller, "−", hasWords) {
                        place.resizeTo(visible, visible.width / WindowPlace.STEP)
                    }
                }
                SizeButton(Res.string.video_larger, "+", hasWords) {
                    place.resizeTo(visible, visible.width * WindowPlace.STEP)
                }
                Spacer(Modifier.weight(1f))
                Corner(
                    resizeLabel,
                    Modifier.pointerInput(place) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            // Follows whichever direction the finger moves more.
                            val byHeight = drag.y * currentShape.ratio
                            val growth = if (abs(drag.x) > abs(byHeight)) drag.x else byHeight
                            place.resizeTo(current, current.width + growth.toDp().value)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SizeButton(
    label: StringResource,
    sign: String,
    hasWords: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(label)
    if (hasWords) {
        TextButton(onClick) { Text(name) }
    } else {
        IconButton(onClick, Modifier.semantics { contentDescription = name }) {
            Text(sign, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun Corner(
    label: StringResource,
    modifier: Modifier,
) {
    val description = stringResource(label)
    val color = LocalContentColor.current

    Canvas(modifier.size(48.dp).semantics { contentDescription = description }) {
        val end = size.width - 10.dp.toPx()
        listOf(8.dp, 15.dp, 22.dp).forEach { length ->
            drawLine(color, Offset(end - length.toPx(), end), Offset(end, end - length.toPx()), 2.dp.toPx())
        }
    }
}

/** In dp. The longest words need this much beside the other buttons. */
private const val WORDS_WIDTH = 300f
private const val SIGNS_WIDTH = 192f
