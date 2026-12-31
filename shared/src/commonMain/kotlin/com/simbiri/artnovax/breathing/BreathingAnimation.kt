package com.simbiri.artnovax.breathing

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.breathe_hold
import com.simbiri.artnovax.resources.breathe_in
import com.simbiri.artnovax.resources.breathe_out
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shows when to breathe, again and again. Starts anew when the [guide] changes. */
@Composable
fun BreathingAnimation(
    guide: BreathingGuide,
    size: Dp = 240.dp,
) {
    var millis by remember(guide) { mutableLongStateOf(0) }
    LaunchedEffect(guide) {
        // Its own clock, because devices can switch off all other animations.
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { millis = it - start }
    }
    // The words change rarely, so only the drawing follows every frame.
    val phase by remember(guide) { derivedStateOf { guide.momentAt(millis).phase } }
    val secondsLeft by remember(guide) { derivedStateOf { guide.momentAt(millis).secondsLeft } }
    val colors = MaterialTheme.colorScheme
    val isFilled = guide.look != BreathingShape.SQUARE

    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val moment = guide.momentAt(millis)
                when (guide.look) {
                    BreathingShape.CIRCLE -> circle(moment, colors.primaryContainer)
                    BreathingShape.SQUARE -> square(guide, moment, colors.primaryContainer, colors.primary)
                    BreathingShape.FLOWER -> flower(moment, colors.primaryContainer, colors.primary)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val color = if (isFilled) colors.onPrimaryContainer else colors.onSurface
                Text(
                    text = stringResource(phase.label),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleLarge,
                    color = color,
                )
                // Hearing every second would disturb more than help.
                Text(
                    text = "$secondsLeft",
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                )
            }
        }
    }
}

private fun DrawScope.circle(
    moment: BreathMoment,
    color: Color,
) = drawCircle(color, radius = size.minDimension / 2 * (SMALL + (1 - SMALL) * moment.fullness))

/**
 * Up while breathing in, right while holding, down while breathing out, and
 * back. Without a hold, its side is missing: three sides make a triangle.
 */
private fun DrawScope.square(
    guide: BreathingGuide,
    moment: BreathMoment,
    lineColor: Color,
    dotColor: Color,
) {
    val radius = 12.dp.toPx()
    val end = size.minDimension - radius
    val start = Offset(radius, end)
    val afterIn = Offset(radius, radius)
    val afterHold = if (guide.holdSeconds > 0) Offset(end, radius) else afterIn
    val afterOut = if (guide.restSeconds > 0) Offset(end, end) else start
    val corners = listOf(start, afterIn, afterHold, afterOut, start)

    corners.zipWithNext { from, to -> drawLine(lineColor, from, to, 6.dp.toPx(), StrokeCap.Round) }
    val side = moment.phase.ordinal
    drawCircle(dotColor, radius, lerp(corners[side], corners[side + 1], moment.progress))
}

/** Closed petals lie on top of each other, so only their light colour may add up below the words. */
private fun DrawScope.flower(
    moment: BreathMoment,
    color: Color,
    edgeColor: Color,
) {
    val petal = size.minDimension / 4 * (SMALL + (1 - SMALL) * moment.fullness)
    val distance = petal * moment.fullness
    repeat(PETALS) { index ->
        val angle = 2 * PI * index / PETALS + moment.fullness * PI / 4
        val middle = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * distance
        drawCircle(color, petal, middle, alpha = 0.5f)
        drawCircle(edgeColor, petal, middle, alpha = 0.3f, style = Stroke(1.5.dp.toPx()))
    }
}

internal val BreathPhase.label: StringResource
    get() = when (this) {
        BreathPhase.IN -> Res.string.breathe_in
        BreathPhase.OUT -> Res.string.breathe_out
        BreathPhase.HOLD, BreathPhase.REST -> Res.string.breathe_hold
    }

private const val SMALL = 0.55f
private const val PETALS = 8
