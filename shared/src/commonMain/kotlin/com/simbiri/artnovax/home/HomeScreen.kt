package com.simbiri.artnovax.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.Message
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.SavedCopyNote
import com.simbiri.artnovax.catalog.ui.SessionCard
import com.simbiri.artnovax.catalog.ui.label
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.resources.*
import kotlin.time.Clock
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeScreen(
    model: HomeViewModel,
    onContinue: (Run) -> Unit,
    onOpenSession: (id: String) -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSessions: () -> Unit,
) {
    val language = LocalLocale.current.language
    // Also when the user comes back later, because the time of day matters.
    LaunchedEffect(model) { model.load(language) }
    val hour = remember(model.suggestions) {
        Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).hour
    }
    val suggestions = model.suggestions
    // Nothing is missing when the only suggestion is already being continued.
    val hasOnlyUnfinished = model.visibleSuggestions.isEmpty() && !suggestions?.recommendations.isNullOrEmpty()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Greeting(model.firstName, hour)
                model.unfinished?.let { ContinueCard(it, onContinue = { onContinue(it) }) }
                if (suggestions?.supportSuggested == true) {
                    Text(stringResource(Res.string.home_support), style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
                }
                if (!hasOnlyUnfinished) {
                    Text(
                        text = stringResource(Res.string.home_suggestions),
                        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                when {
                    suggestions == null ->
                        NothingToShow(model.loading, onRetry = { model.load(language) })
                    suggestions.recommendations.isEmpty() && model.loading == Loading.DONE ->
                        Message(Res.string.home_no_suggestions)
                    else -> SavedCopyNote(model.loading, onRetry = { model.load(language) })
                }
            }
        }
        items(model.visibleSuggestions, key = { it.session.id }) { suggestion ->
            SessionCard(
                session = suggestion.session,
                onClick = { onOpenSession(suggestion.session.id) },
                reason = suggestion.reasons.mapNotNull { reasonText(it, hour) }.joinToString(" · ").ifEmpty { null },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenSessions) { Text(stringResource(Res.string.home_all_sessions)) }
                // Already further up when support is suggested.
                if (suggestions?.supportSuggested != true) {
                    TextButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
                }
            }
        }
    }
}

@Composable
private fun Greeting(
    firstName: String?,
    hour: Int,
) {
    val greeting = stringResource(
        when (hour) {
            in 5..11 -> Res.string.greeting_morning
            in 12..17 -> Res.string.greeting_afternoon
            else -> Res.string.greeting_evening
        }
    )
    Text(
        text = if (firstName == null) greeting else stringResource(Res.string.greeting_name, greeting, firstName),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ContinueCard(
    run: Run,
    onContinue: () -> Unit,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.home_continue), style = MaterialTheme.typography.labelLarge)
        Text(run.session.title, style = MaterialTheme.typography.titleLarge)
        Text(
            text = if (run.stage == RunStage.AFTER) {
                stringResource(Res.string.home_almost_done)
            } else {
                stringResource(Res.string.home_step, run.stepIndex + 1, run.session.steps.size, run.step?.title.orEmpty())
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onContinue) { Text(stringResource(Res.string.continue_session)) }
    }
}

/** Null for reasons that this version does not know. */
@Composable
private fun reasonText(
    reason: Suggestion.Reason,
    hour: Int,
): String? {
    val goal = reason.knownGoal?.let { stringResource(it.label).lowercase() }

    return when (reason.code) {
        "GENTLE_FOR_NOW" -> stringResource(Res.string.reason_gentle)
        "GOAL_HELPED_BEFORE" -> goal?.let { stringResource(Res.string.reason_helped, it) }
        "RATED_HIGHLY" -> stringResource(Res.string.reason_rated)
        "FITS_TIME_OF_DAY" -> stringResource(timeOfDayReason(hour))
        "NEW_FOR_YOU" -> stringResource(Res.string.reason_new)
        "SUPPORTS_GOAL" -> goal?.let { stringResource(Res.string.reason_goal, it) }
        else -> null
    }
}

private fun timeOfDayReason(
    hour: Int,
): StringResource = if (hour in 5..11) Res.string.reason_morning else Res.string.reason_evening
