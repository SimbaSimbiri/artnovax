package com.simbiri.artnovax.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Shows a finished drawing completely, whatever size it was drawn in. */
@Composable
fun DrawingView(
    strokes: List<Stroke>,
    description: String,
    modifier: Modifier = Modifier,
    /** What the strokes were painted in, on a [page] of this size. */
    outline: Outline? = null,
    page: Size? = null,
) {
    val outlinePage = page?.takeIf { outline != null }?.let { Rect(Offset.Zero, it) }
    val area = remember(strokes, outline, page) {
        val drawn = areaOf(strokes) ?: return@remember null
        val lines = outlinePage?.let { outline?.areaOn(it) } ?: return@remember drawn
        Rect(
            left = minOf(drawn.left, lines.left),
            top = minOf(drawn.top, lines.top),
            right = maxOf(drawn.right, lines.right),
            bottom = maxOf(drawn.bottom, lines.bottom),
        )
    } ?: return
    val renderer = remember { StrokeRenderer() }

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio((area.width / area.height).coerceIn(0.9f, 2.5f))
            .clip(MaterialTheme.shapes.medium)
            .background(PAPER)
            .semantics { contentDescription = description }
            .drawBehind {
                val scale = minOf(size.width / area.width, size.height / area.height)
                val left = (size.width - area.width * scale) / 2
                val top = (size.height - area.height * scale) / 2
                val canvas = drawContext.canvas
                canvas.save()
                canvas.translate(left, top)
                canvas.scale(scale, scale)
                canvas.translate(-area.left, -area.top)
                renderer.drawLayers(canvas, strokes, area)
                canvas.restore()
                if (outlinePage != null) {
                    val corner = Offset(left - area.left * scale, top - area.top * scale)
                    outline?.draw(this, Rect(corner, outlinePage.size * scale))
                }
            },
    )
}

/** Everything that was drawn with some room around it, or null for nothing. */
private fun areaOf(
    strokes: List<Stroke>,
): Rect? {
    val drawn = strokes.filter { !it.tool.isEraser && it.points.isNotEmpty() }.ifEmpty { return null }
    val margin = drawn.maxOf { it.width } + 24f

    return Rect(
        left = drawn.minOf { it.bounds.left } - margin,
        top = drawn.minOf { it.bounds.top } - margin,
        right = drawn.maxOf { it.bounds.right } + margin,
        bottom = drawn.maxOf { it.bounds.bottom } + margin,
    )
}
