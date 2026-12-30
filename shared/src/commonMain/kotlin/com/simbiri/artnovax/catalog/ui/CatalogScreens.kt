package com.simbiri.artnovax.catalog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.catalog.SessionSummary
import com.simbiri.artnovax.catalog.intensityOf
import com.simbiri.artnovax.media.KeepOffline
import com.simbiri.artnovax.media.MediaOwner
import com.simbiri.artnovax.media.MediaPicture
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One column on phones and more on wide screens. */
@Composable
fun SessionListScreen(
    model: SessionListViewModel,
    onOpen: (SessionSummary) -> Unit,
) {
    // Also when the user comes back later, because sessions may have changed.
    LaunchedEffect(model) { model.load() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScreenTitle(stringResource(Res.string.destination_sessions))
                if (model.goals.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        model.goals.forEach { goal ->
                            FilterChip(
                                selected = model.goal == goal,
                                onClick = { model.toggle(goal) },
                                label = { Text(stringResource(goal.label)) },
                            )
                        }
                    }
                }
                if (model.sessions != null) SavedCopyNote(model.loading, onRetry = model::load)
            }
        }
        items(model.visibleSessions, key = { it.id }) { SessionCard(it, onClick = { onOpen(it) }) }

        if (model.sessions.isNullOrEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (model.sessions == null) {
                    NothingToShow(model.loading, onRetry = model::load)
                } else if (model.loading == Loading.DONE) {
                    Message(Res.string.sessions_none)
                }
            }
        }
    }
}

@Composable
internal fun SessionCard(
    session: SessionSummary,
    onClick: () -> Unit,
    /** Why it is suggested. */
    reason: String? = null,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
            reason?.let {
                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(session.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                text = session.tagline ?: session.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Facts(session.estimatedDurationMinutes, session.moduleCount, session.intensity)
            val goals = session.goals.map { stringResource(it.label) }
            if (goals.isNotEmpty()) SmallText(goals.joinToString(" · "))
        }
    }
}

@Composable
fun SessionDetailsScreen(
    model: SessionDetailsViewModel,
    onStart: () -> Unit,
    onReport: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.back))
        }
        val session = model.session

        if (session == null || model.loading == Loading.GONE) {
            NothingToShow(model.loading, onRetry = model::load)
        } else {
            Box(Modifier.weight(1f)) { Details(session, model.loading, onRetry = model::load, onReport) }
            StartButtons(
                isUnfinished = model.unfinished != null,
                onStart = onStart,
                onStartOver = {
                    model.giveUpUnfinished()
                    onStart()
                },
            )
        }
    }
}

/** Always visible below the details. */
@Composable
private fun StartButtons(
    isUnfinished: Boolean,
    onStart: () -> Unit,
    onStartOver: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
) {
    if (isUnfinished) OutlinedButton(onClick = onStartOver) { Text(stringResource(Res.string.start_over)) }
    Button(onClick = onStart, modifier = Modifier.widthIn(min = 160.dp)) {
        Text(stringResource(if (isUnfinished) Res.string.continue_session else Res.string.start_session))
    }
}

@Composable
private fun Details(
    session: SessionDetails,
    loading: Loading,
    onRetry: () -> Unit,
    onReport: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Readable {
                ScreenTitle(session.title)
                session.tagline?.let {
                    Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                Facts(session.estimatedDurationMinutes, session.steps.size, session.intensity)
                val owner = MediaOwner(session.id)
                session.coverAsset?.takeIf { it.isPicture }?.let { MediaPicture(owner, it) }
                SavedCopyNote(loading, onRetry)
                Text(session.description, style = MaterialTheme.typography.bodyLarge)

                val goals = session.goals.map { stringResource(it.label) }
                if (goals.isNotEmpty()) {
                    SectionTitle(Res.string.session_supports)
                    Text(goals.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                }
                if (session.cautions.isNotEmpty()) Cautions(session.cautions)
                KeepOffline(owner, session.media)
                SectionTitle(Res.string.session_steps)
            }
        }
        itemsIndexed(session.steps, key = { _, step -> step.id }) { index, step ->
            Readable { Step(number = index + 1, step) }
        }
        item { Readable { TextButton(onClick = onReport) { Text(stringResource(Res.string.report)) } } }
    }
}

@Composable
private fun Cautions(
    cautions: List<Caution>,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.session_good_to_know),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            cautions.forEach { Text(stringResource(it.label), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Step(
    number: Int,
    step: SessionStep,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "$number",
            // Keeps the texts in line, although digits differ in width.
            modifier = Modifier.widthIn(min = 24.dp),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(step.title, style = MaterialTheme.typography.titleMedium)
            SmallText(
                listOfNotNull(
                    stringResource(step.activity.label),
                    stringResource(Res.string.minutes, step.minutes),
                    if (step.video != null) stringResource(Res.string.step_with_video) else null,
                    if (step.isSkippable) stringResource(Res.string.step_optional) else null,
                ).joinToString(" · ")
            )
            Text(
                text = stringResource(Res.string.step_why, step.whyThisHelps),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Facts(
    minutes: Int,
    steps: Int,
    intensity: String,
) = SmallText(
    listOfNotNull(
        stringResource(Res.string.minutes, minutes),
        pluralStringResource(Res.plurals.steps, steps, steps),
        intensityOf(intensity)?.let { stringResource(it.label) },
    ).joinToString(" · ")
)

/** Tells that what is shown may be out of date. */
@Composable
internal fun SavedCopyNote(
    loading: Loading,
    onRetry: () -> Unit,
) {
    if (loading != Loading.OFFLINE && loading != Loading.FAILED) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(
                if (loading == Loading.OFFLINE) Res.string.saved_copy_offline else Res.string.saved_copy_failed
            ),
            modifier = Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onRetry) { Text(stringResource(Res.string.try_again)) }
    }
}

@Composable
internal fun NothingToShow(
    loading: Loading,
    onRetry: () -> Unit,
) = when (loading) {
    Loading.RUNNING, Loading.DONE -> Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) {
        CircularProgressIndicator()
    }
    Loading.GONE -> Message(Res.string.session_gone)
    Loading.OFFLINE -> Message(Res.string.error_offline, onRetry)
    Loading.FAILED -> Message(Res.string.error_server, onRetry)
}

@Composable
internal fun Message(
    text: StringResource,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(text),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) OutlinedButton(onClick = onRetry) { Text(stringResource(Res.string.try_again)) }
    }
}

/** Long lines are hard to read on wide screens. */
@Composable
private fun Readable(
    content: @Composable () -> Unit,
) = Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), Arrangement.spacedBy(12.dp)) { content() }

@Composable
private fun ScreenTitle(
    text: String,
) = Text(
    text = text,
    modifier = Modifier.semantics { heading() },
    style = MaterialTheme.typography.headlineMedium,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun SectionTitle(
    text: StringResource,
) = Text(
    text = stringResource(text),
    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

@Composable
private fun SmallText(
    text: String,
) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
