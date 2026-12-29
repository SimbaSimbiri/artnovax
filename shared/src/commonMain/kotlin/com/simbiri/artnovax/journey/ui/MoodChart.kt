package com.simbiri.artnovax.journey.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.journey.Journey.MoodChange
import com.simbiri.artnovax.player.ui.MOODS
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * One mark for each session: a ring for the mood before, a dot for the mood
 * after, and a line between them. Shape tells them apart, not only colour.
 *
 * The list of past sessions below has the same moods in words, so screen
 * readers only get a summary here.
 */
@Composable
internal fun MoodChart(
    moods: List<MoodChange>,
    modifier: Modifier = Modifier,
) {
    var selected by remember(moods) { mutableStateOf<Int?>(null) }
    val after = MaterialTheme.colorScheme.primary
    val before = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val grid = MaterialTheme.colorScheme.outlineVariant
    val summary = stringResource(Res.string.mood_chart_summary, moods.size)

    Column(modifier.clearAndSetSemantics { contentDescription = summary }, Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendEntry(stringResource(Res.string.mood_legend_before)) { mark(center, before, surface, isFilled = false) }
            LegendEntry(stringResource(Res.string.mood_legend_after)) { mark(center, after, surface, isFilled = true) }
        }
        Row(Modifier.fillMaxWidth().height(180.dp), Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxHeight(), Arrangement.SpaceBetween) {
                AxisLabel(stringResource(MOODS.last()))
                AxisLabel(stringResource(MOODS[MOODS.size / 2]))
                AxisLabel(stringResource(MOODS.first()))
            }
            Canvas(
                Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp).pointerInput(moods) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val isLeaving = event.type == PointerEventType.Exit
                            // The whole column of a session reacts, not only its small mark.
                            val column = event.changes.first().position.x / size.width * moods.size
                            selected = if (isLeaving) null else column.toInt().coerceIn(0, moods.lastIndex)
                        }
                    }
                },
            ) {
                for (level in MOODS.indices) {
                    val y = heightOf(level + 1)
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                moods.forEachIndexed { index, mood ->
                    val x = size.width * (index + 0.5f) / moods.size
                    if (index == selected) {
                        drawLine(grid, Offset(x, 0f), Offset(x, size.height), 12.dp.toPx(), StrokeCap.Round)
                    }
                    val start = Offset(x, heightOf(mood.before))
                    val end = Offset(x, heightOf(mood.after))
                    drawLine(before, start, end, 2.dp.toPx())
                    // With the same mood twice, the ring stays visible around the dot.
                    mark(start, before, surface, isFilled = false)
                    mark(end, after, surface, isFilled = true)
                }
            }
        }
        // Keeps its place, so that nothing jumps.
        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp), Alignment.CenterStart) {
            val mood = selected?.let(moods::getOrNull)
            Text(
                text = if (mood == null) {
                    stringResource(Res.string.mood_chart_hint, dateText(moods.first().run.localDate))
                } else {
                    stringResource(
                        Res.string.mood_chart_details,
                        dateText(mood.run.localDate),
                        mood.run.sessionTitle,
                        moodChangeText(mood.before, mood.after),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun DrawScope.heightOf(
    mood: Int,
): Float = size.height * (1f - (mood - 1) / (MOODS.size - 1f))

private fun DrawScope.mark(
    center: Offset,
    color: Color,
    surface: Color,
    isFilled: Boolean,
) {
    if (isFilled) {
        drawCircle(color, 4.5.dp.toPx(), center)
    } else {
        drawCircle(surface, 6.dp.toPx(), center)
        drawCircle(color, 6.dp.toPx(), center, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun LegendEntry(
    text: String,
    draw: DrawScope.() -> Unit,
) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(Modifier.size(16.dp)) { draw() }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AxisLabel(
    text: String,
) = Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
