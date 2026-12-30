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
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * Where a video floats and how wide it is, in dp. May not fit any more after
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
    ): Place {
        val largest = minOf(areaWidth, (areaHeight - BAR_HEIGHT) * RATIO).coerceAtLeast(1f)
        val smallest = minOf(MIN_WIDTH, largest)
        val width = (if (width == 0f) areaWidth * FIRST_SHARE else width).coerceIn(smallest, largest)

        return Place(
            left = left.coerceIn(0f, areaWidth - width),
            top = top.coerceIn(0f, (areaHeight - BAR_HEIGHT - width / RATIO).coerceAtLeast(0f)),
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
        private const val FIRST_SHARE = 0.6f
    }
}

/**
 * Lets the user keep a video in sight while drawing around it. The bar moves
 * it. Everything is below the video, because YouTube allows nothing on top.
 */
@Composable
internal fun FloatingWindow(
    place: WindowPlace,
    onClose: () -> Unit,
    video: @Composable (Modifier) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val visible = place.placeIn(maxWidth.value, maxHeight.value)
    val current by rememberUpdatedState(visible)

    Surface(
        modifier = Modifier.offset(visible.left.dp, visible.top.dp).width(visible.width.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp,
    ) {
        Column {
            video(Modifier.fillMaxWidth().height((visible.width / WindowPlace.RATIO).dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(WindowPlace.BAR_HEIGHT.dp).pointerInput(place) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        place.moveBy(current, drag.x.toDp().value, drag.y.toDp().value)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.video_hide))
                }
                TextButton(onClick = { place.resizeTo(visible, visible.width / WindowPlace.STEP) }) {
                    Text(stringResource(Res.string.video_smaller))
                }
                TextButton(onClick = { place.resizeTo(visible, visible.width * WindowPlace.STEP) }) {
                    Text(stringResource(Res.string.video_larger))
                }
                Spacer(Modifier.weight(1f))
                Corner(
                    Modifier.pointerInput(place) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            // Follows whichever direction the finger moves more.
                            val byHeight = drag.y * WindowPlace.RATIO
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
private fun Corner(
    modifier: Modifier,
) {
    val description = stringResource(Res.string.video_resize)
    val color = LocalContentColor.current

    Canvas(modifier.size(48.dp).semantics { contentDescription = description }) {
        val end = size.width - 10.dp.toPx()
        listOf(8.dp, 15.dp, 22.dp).forEach { length ->
            drawLine(color, Offset(end - length.toPx(), end), Offset(end, end - length.toPx()), 2.dp.toPx())
        }
    }
}
