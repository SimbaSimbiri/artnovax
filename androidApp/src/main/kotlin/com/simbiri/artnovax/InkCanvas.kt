package com.simbiri.artnovax

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.simbiri.artnovax.drawingtest.ComparisonCanvas

/**
 * Google's drawing library, which only works on Android. Compared with the
 * shared canvas on the drawing test screen.
 */
val InkComparison = ComparisonCanvas("Android Ink") { color, width, modifier ->
    InkCanvas(color, width, modifier)
}

private const val SHAPE_PRECISION = 0.1f

@Composable
private fun InkCanvas(
    color: Color,
    width: Float,
    modifier: Modifier,
) {
    val strokes = remember { mutableStateListOf<Stroke>() }
    val renderer = remember { CanvasStrokeRenderer.create() }
    val unscaled = remember { Matrix() }
    val brush = remember(color, width) {
        Brush.createWithColorIntArgb(StockBrushes.pressurePen(), color.toArgb(), width, SHAPE_PRECISION)
    }

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                strokes.forEach { renderer.draw(canvas.nativeCanvas, it, unscaled) }
            }
        }
        InProgressStrokes(
            defaultBrush = brush,
            nextBrush = { brush },
            onStrokesFinished = { strokes += it },
        )
    }
}
