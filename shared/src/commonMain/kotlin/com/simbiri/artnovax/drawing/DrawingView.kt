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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Shows a finished drawing completely, whatever size it was drawn in. */
@Composable
fun DrawingView(
    strokes: List<Stroke>,
    description: String,
    modifier: Modifier = Modifier,
) {
    val area = remember(strokes) { areaOf(strokes) } ?: return
    val renderer = remember { StrokeRenderer() }

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio((area.width / area.height).coerceIn(0.9f, 2.5f))
            .clip(MaterialTheme.shapes.medium)
            .background(PAPER)
            .semantics { contentDescription = description }
            // Erased parts would otherwise be cut out of the paper too.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                val scale = minOf(size.width / area.width, size.height / area.height)
                val canvas = drawContext.canvas
                canvas.save()
                canvas.translate((size.width - area.width * scale) / 2, (size.height - area.height * scale) / 2)
                canvas.scale(scale, scale)
                canvas.translate(-area.left, -area.top)
                strokes.forEach { renderer.draw(canvas, it) }
                canvas.restore()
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
