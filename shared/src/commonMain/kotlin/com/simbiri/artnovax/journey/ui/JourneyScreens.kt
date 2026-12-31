package com.simbiri.artnovax.journey.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.Message
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.SavedCopyNote
import com.simbiri.artnovax.drawing.DrawingView
import com.simbiri.artnovax.journey.Journey
import com.simbiri.artnovax.journey.PastRun
import com.simbiri.artnovax.media.MediaOwner
import com.simbiri.artnovax.media.rememberOutline
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunStatus
import com.simbiri.artnovax.player.ui.MOODS
import com.simbiri.artnovax.player.ui.RATINGS
import com.simbiri.artnovax.resources.*
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun JourneyScreen(
    model: JourneyViewModel,
    onOpen: (PastRun) -> Unit,
) {
    LaunchedEffect(model) { model.load() }
    val journey = model.journey

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Readable {
                Title(stringResource(Res.string.destination_journey))
                when {
                    journey == null -> NothingToShow(model.loading, onRetry = model::load)
                    journey.runs.isEmpty() -> Message(Res.string.journey_empty)
                    else -> {
                        SavedCopyNote(model.loading, onRetry = model::load)
                        Summary(journey)
                        if (journey.moods.isNotEmpty()) Moods(journey)
                        Subtitle(Res.string.past_sessions)
                    }
                }
            }
        }
        items(journey?.runs.orEmpty(), key = { it.id }) { run ->
            Readable { PastRunCard(run, onClick = { onOpen(run) }) }
        }
    }
}

@Composable
private fun Summary(
    journey: Journey,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Fact(
        value = pluralStringResource(Res.plurals.days, journey.currentStreakDays, journey.currentStreakDays),
        label = stringResource(Res.string.streak_now),
        details = stringResource(Res.string.streak_longest, journey.longestStreakDays),
    )
    Fact(
        value = "${journey.completedSessions}",
        label = stringResource(Res.string.sessions_finished),
    )
    Fact(
        value = stringResource(Res.string.minutes, journey.totalMinutes),
        label = stringResource(Res.string.time_for_yourself),
    )
}

@Composable
private fun Fact(
    value: String,
    label: String,
    details: String? = null,
) = Surface(
    modifier = Modifier.widthIn(min = 140.dp),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    // Read as one piece by screen readers.
    Column(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium)
        details?.let { SmallText(it) }
    }
}

@Composable
private fun Moods(
    journey: Journey,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.mood_chart_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        if (journey.feelsBetterAfterwards) {
            Text(stringResource(Res.string.mood_often_better), style = MaterialTheme.typography.bodyMedium)
        }
        MoodChart(journey.moods)
    }
}

@Composable
private fun PastRunCard(
    run: PastRun,
    onClick: () -> Unit,
) = Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Text(run.sessionTitle, style = MaterialTheme.typography.titleMedium)
        SmallText(factsOf(run))
        if (run.moodBefore != null || run.moodAfter != null) SmallText(moodChangeText(run.moodBefore, run.moodAfter))
    }
}

@Composable
fun PastRunScreen(
    model: PastRunViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(model.deletion) { if (model.deletion == Loading.DONE) onBack() }
    var asksForDeletion by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.back))
        }
        val run = model.run ?: return@Column

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Readable {
                Details(run)
                OnlyOnThisDevice(model, model.local)

                if (model.deletion == Loading.OFFLINE || model.deletion == Loading.FAILED) {
                    Text(
                        text = stringResource(
                            if (model.deletion == Loading.OFFLINE) Res.string.delete_offline else Res.string.error_server
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(onClick = { asksForDeletion = true }, enabled = !model.isDeleting) {
                    Text(stringResource(Res.string.delete_run))
                }
            }
        }
    }

    if (asksForDeletion) {
        AlertDialog(
            onDismissRequest = { asksForDeletion = false },
            title = { Text(stringResource(Res.string.delete_run_question)) },
            text = { Text(stringResource(Res.string.delete_run_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asksForDeletion = false
                        model.delete()
                    },
                ) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { asksForDeletion = false }) { Text(stringResource(Res.string.keep)) }
            },
        )
    }
}

@Composable
private fun Details(
    run: PastRun,
) {
    Title(run.sessionTitle)
    SmallText(factsOf(run))
    if (run.moodBefore != null || run.moodAfter != null) {
        Subtitle(Res.string.how_you_felt)
        Text(moodChangeText(run.moodBefore, run.moodAfter), style = MaterialTheme.typography.bodyLarge)
    }
    run.reflectionNote?.let {
        Subtitle(Res.string.your_note)
        Text(it, style = MaterialTheme.typography.bodyLarge)
    }
    run.rating?.let {
        Subtitle(Res.string.rating)
        Text(stringResource(RATINGS[it - 1]), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun OnlyOnThisDevice(
    model: PastRunViewModel,
    local: Run?,
) {
    if (local == null) {
        SmallText(stringResource(Res.string.made_elsewhere))
        return
    }
    model.drawings.forEach { (step, drawing) ->
        Subtitle(step.title)
        // Without its lines, which may be gone by now, the painting is still worth showing.
        val outline = rememberOutline(MediaOwner(local.session.id), step.assets.find { it.isOutline })
        DrawingView(
            strokes = remember(drawing) { drawing.visibleStrokes },
            description = stringResource(Res.string.drawing_of, step.title),
            outline = outline?.value,
            page = drawing.page,
        )
    }
    local.session.steps.forEach { step ->
        val text = local.texts[step.id]?.trim().orEmpty()
        if (text.isNotEmpty()) {
            Subtitle(step.title)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun factsOf(
    run: PastRun,
): String = listOfNotNull(
    dateText(run.localDate),
    if (run.minutes > 0) stringResource(Res.string.minutes, run.minutes) else null,
    if (run.status == RunStatus.COMPLETED) null else stringResource(Res.string.not_finished),
).joinToString(" · ")

/** Works with only one of the two, because both are optional. */
@Composable
internal fun moodChangeText(
    before: Int?,
    after: Int?,
): String {
    val first = before?.let { stringResource(MOODS[it - 1]) }
    val second = after?.let { stringResource(MOODS[it - 1]) }

    return when {
        first == null -> stringResource(Res.string.mood_only_after, second.orEmpty())
        second == null -> stringResource(Res.string.mood_only_before, first)
        else -> stringResource(Res.string.mood_change, first, second)
    }
}

@Composable
internal fun dateText(
    date: LocalDate,
): String {
    val months = stringArrayResource(Res.array.months)
    // Empty for a moment while the names are loading.
    val month = months.getOrNull(date.month.ordinal).orEmpty()
    return stringResource(Res.string.date, date.day, month, date.year)
}

@Composable
private fun Readable(
    content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), Arrangement.spacedBy(12.dp), content = content)

@Composable
private fun Title(
    text: String,
) = Text(
    text = text,
    modifier = Modifier.semantics { heading() },
    style = MaterialTheme.typography.headlineMedium,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun Subtitle(text: StringResource) = Subtitle(stringResource(text))

@Composable
private fun Subtitle(
    text: String,
) = Text(
    text = text,
    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

@Composable
private fun SmallText(
    text: String,
) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
