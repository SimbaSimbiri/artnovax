package com.simbiri.artnovax.breathing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Lets those who write sessions set up the animation, and shows it at once. */
@Composable
fun BreathingChoices(
    guide: BreathingGuide,
    onChange: (BreathingGuide) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RHYTHMS.forEach { (label, rhythm) ->
            FilterChip(
                selected = guide.hasRhythmOf(rhythm),
                onClick = { onChange(rhythm) },
                label = { Text(stringResource(label)) },
            )
        }
    }
    BreathPhase.entries.forEach { phase -> Seconds(phase, guide, onChange) }
    Text(stringResource(Res.string.breathing_shape), style = MaterialTheme.typography.titleMedium)
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BreathingShape.entries.forEach { shape ->
            FilterChip(
                selected = guide.look == shape,
                onClick = { onChange(guide.copy(shape = shape.name)) },
                label = { Text(stringResource(shape.label)) },
            )
        }
    }
    BreathingAnimation(guide, size = 200.dp)
    if (guide.includesHolding) {
        Text(stringResource(Res.string.breathing_hold_note), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Seconds(
    phase: BreathPhase,
    guide: BreathingGuide,
    onChange: (BreathingGuide) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val name = stringResource(phase.setting)
    val seconds = guide.secondsOf(phase)
    val less = stringResource(Res.string.breathing_less, name)
    val more = stringResource(Res.string.breathing_more, name)

    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    OutlinedButton(
        onClick = { onChange(guide.with(phase, seconds - 1)) },
        modifier = Modifier.semantics { contentDescription = less },
        enabled = seconds > phase.range.first,
    ) { Text("−") }
    Text(
        text = stringResource(Res.string.seconds, seconds),
        modifier = Modifier.widthIn(min = 44.dp),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    OutlinedButton(
        onClick = { onChange(guide.with(phase, seconds + 1)) },
        modifier = Modifier.semantics { contentDescription = more },
        enabled = seconds < phase.range.last,
    ) { Text("+") }
}

private val BreathPhase.setting: StringResource
    get() = when (this) {
        BreathPhase.IN -> Res.string.breathe_in
        BreathPhase.HOLD -> Res.string.breathing_hold_full
        BreathPhase.OUT -> Res.string.breathe_out
        BreathPhase.REST -> Res.string.breathing_hold_empty
    }

private val BreathingShape.label: StringResource
    get() = when (this) {
        BreathingShape.CIRCLE -> Res.string.shape_circle
        BreathingShape.SQUARE -> Res.string.shape_square
        BreathingShape.FLOWER -> Res.string.shape_flower
    }

private val RHYTHMS = listOf(
    Res.string.rhythm_calm to BreathingGuide.CALM,
    Res.string.rhythm_even to BreathingGuide.EVEN,
    Res.string.rhythm_box to BreathingGuide.BOX,
    Res.string.rhythm_long_out to BreathingGuide.LONG_OUT,
)
