package com.simbiri.artnovax.player.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.drawing.DrawingBoard
import com.simbiri.artnovax.focus.FocusChoices
import com.simbiri.artnovax.focus.FocusRepository
import com.simbiri.artnovax.focus.KeepFocus
import com.simbiri.artnovax.media.MediaOwner
import com.simbiri.artnovax.media.StepMedia
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.resources.*
import com.simbiri.artnovax.video.FloatingVideo
import com.simbiri.artnovax.video.StepVideo
import com.simbiri.artnovax.video.WatchButton
import com.simbiri.artnovax.video.rememberStepVideoState
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlayerScreen(
    model: PlayerViewModel,
    focus: FocusRepository,
    onOpenHelp: () -> Unit,
    onClose: () -> Unit,
) {
    CountTimeWhileVisible(model)
    val run = model.run
    val focusSettings by focus.settings.collectAsState()
    val focusChoices = @Composable { FocusChoices(focusSettings, focus::change) }

    // A pause also gives back the rest of the device.
    val isPracticing = run?.stage == RunStage.STEPS || run?.stage == RunStage.AFTER
    if (isPracticing && !model.isPaused) KeepFocus(focusSettings)

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        TopRow(run, model.isPaused, onPause = model::togglePause, onOpenHelp, onClose)

        when {
            model.isMissing -> Centered {
                Text(stringResource(Res.string.session_not_saved), textAlign = TextAlign.Center)
                OutlinedButton(onClick = model::load) { Text(stringResource(Res.string.try_again)) }
            }
            run == null -> Centered { CircularProgressIndicator() }
            run.stage == RunStage.BEFORE -> Before(run, model, focusChoices)
            run.stage == RunStage.STEPS -> run.step?.let { StepStage(it, run, model, onOpenHelp, focusChoices) }
            run.stage == RunStage.AFTER -> After(run, model)
            run.stage == RunStage.DONE -> Done(run, onClose)
        }
    }
}

/** Does not count while the app is in the background, and saves before. */
@Composable
private fun CountTimeWhileVisible(
    model: PlayerViewModel,
) {
    val owner = LocalLifecycleOwner.current

    LaunchedEffect(owner, model) {
        while (true) {
            delay(1_000)
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) model.tick()
        }
    }
    DisposableEffect(owner, model) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) model.saveInput() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun TopRow(
    run: Run?,
    isPaused: Boolean,
    onPause: () -> Unit,
    onOpenHelp: () -> Unit,
    onClose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.close_session))
        }
        if (run?.stage == RunStage.STEPS) {
            val count = run.session.steps.size
            LinearProgressIndicator(
                progress = { run.stepIndex / count.toFloat() },
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            Text(
                text = stringResource(Res.string.step_of, run.stepIndex + 1, count),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onPause) {
                Text(stringResource(if (isPaused) Res.string.resume else Res.string.pause))
            }
        } else {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
        }
    }
}

@Composable
private fun Before(
    run: Run,
    model: PlayerViewModel,
    focusChoices: @Composable () -> Unit,
) = Page {
    Title(run.session.title)
    Text(stringResource(Res.string.leave_any_time), style = MaterialTheme.typography.bodyLarge)
    Question(Res.string.mood_before)
    Scale(MOODS, run.moodBefore, model::chooseMoodBefore)
    Question(Res.string.focus)
    focusChoices()
    Button(onClick = model::begin, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(stringResource(Res.string.begin))
    }
}

@Composable
private fun ColumnScope.StepStage(
    step: SessionStep,
    run: Run,
    model: PlayerViewModel,
    onOpenHelp: () -> Unit,
    focusChoices: @Composable () -> Unit,
) {
    val video = rememberStepVideoState(step.video)

    if (model.isPaused) {
        Centered(Modifier.weight(1f)) {
            Title(stringResource(Res.string.paused))
            Text(stringResource(Res.string.paused_text), textAlign = TextAlign.Center)
            Button(onClick = model::togglePause) { Text(stringResource(Res.string.resume)) }
            TextButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
            Box(Modifier.widthIn(max = 400.dp)) { focusChoices() }
        }
        return
    }

    val buttons = @Composable { StepButtons(step, run, model) }

    if (step.activity.isDrawn) {
        // The drawing gets all the room that is left.
        val drawing = model.drawing ?: return Spacer(Modifier.weight(1f))
        DrawingBoard(
            state = drawing,
            modifier = Modifier.weight(1f),
            header = {
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(4.dp)) {
                    Title(step.title)
                    Text(step.instructions, style = MaterialTheme.typography.bodyLarge)
                    video?.let { WatchButton(it) }
                    StepMedia(MediaOwner(run.session.id), step.assets, isCompact = true)
                }
            },
            footer = buttons,
            overlay = { video?.let { FloatingVideo(it) } },
        )
        return
    }

    Page(Modifier.weight(1f)) {
        Title(step.title)
        Text(step.instructions, style = MaterialTheme.typography.bodyLarge)
        video?.let { StepVideo(it) }
        StepMedia(MediaOwner(run.session.id), step.assets)
        when {
            step.activity == Activity.BREATHING -> BreathingGuide()
            step.activity.isWritten -> {
                WritingField(model.text, Res.string.write_here)
                Hint(Res.string.writing_stays_here)
            }
        }
    }
    buttons()
}

@Composable
private fun StepButtons(
    step: SessionStep,
    run: Run,
    model: PlayerViewModel,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (run.stepIndex > 0) {
        OutlinedButton(onClick = model::previous) { Text(stringResource(Res.string.back)) }
    }
    Spacer(Modifier.weight(1f))
    if (step.isSkippable) TextButton(onClick = model::skip) { Text(stringResource(Res.string.skip)) }
    Button(onClick = { model.next() }) { Text(stringResource(Res.string.next)) }
}

@Composable
private fun After(
    run: Run,
    model: PlayerViewModel,
) = Page {
    Title(stringResource(Res.string.after_title))
    Question(Res.string.mood_after)
    Scale(MOODS, run.moodAfter, model::chooseMoodAfter)
    Question(Res.string.reflection)
    WritingField(model.reflection, Res.string.write_here, maxLength = Run.MAX_REFLECTION_LENGTH)
    Hint(Res.string.reflection_is_sent)
    Question(Res.string.rating)
    Scale(RATINGS, run.rating, model::chooseRating)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = model::previous) { Text(stringResource(Res.string.back)) }
        Button(onClick = model::finish) { Text(stringResource(Res.string.finish)) }
    }
}

@Composable
private fun Done(
    run: Run,
    onClose: () -> Unit,
) = Page {
    Title(stringResource(Res.string.done_title))
    val minutes = (run.activeSeconds + 30) / 60
    Text(
        text = if (minutes < 1) {
            stringResource(Res.string.done_text_short)
        } else {
            stringResource(Res.string.done_text, minutes)
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    // Never judges the mood. A low one only gets a kind word.
    if ((run.moodAfter ?: LOW_MOOD + 1) <= LOW_MOOD) {
        Text(stringResource(Res.string.done_low_mood), style = MaterialTheme.typography.bodyLarge)
    }
    if (run.session.steps.any { it.activity.isDrawn }) Hint(Res.string.drawings_stay_here)
    Button(onClick = onClose) { Text(stringResource(Res.string.done)) }
}

/** Four seconds in and six out, which is slow but needs no holding. */
@Composable
private fun BreathingGuide() {
    val transition = rememberInfiniteTransition()
    val size by transition.animateFloat(
        initialValue = SMALL,
        targetValue = SMALL,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = IN_MILLIS + OUT_MILLIS
                SMALL at 0 using FastOutSlowInEasing
                1f at IN_MILLIS using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Restart,
        ),
    )
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = IN_MILLIS + OUT_MILLIS
                0f at 0
                0f at IN_MILLIS - 1
                1f at IN_MILLIS
            },
        ),
    )
    val isBreathingIn by remember { derivedStateOf { progress < 0.5f } }

    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(240.dp)
                .graphicsLayer { scaleX = size; scaleY = size }
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
        )
        Text(
            text = stringResource(if (isBreathingIn) Res.string.breathe_in else Res.string.breathe_out),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/** Words instead of numbers or faces, which people read differently. */
@Composable
private fun Scale(
    labels: List<StringResource>,
    value: Int?,
    onChoose: (Int) -> Unit,
) = FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    labels.forEachIndexed { index, label ->
        FilterChip(
            selected = value == index + 1,
            onClick = { onChoose(index + 1) },
            label = { Text(stringResource(label)) },
        )
    }
}

@Composable
private fun WritingField(
    state: TextFieldState,
    label: StringResource,
    maxLength: Int = 20_000,
) = OutlinedTextField(
    state = state,
    modifier = Modifier.fillMaxWidth(),
    label = { Text(stringResource(label)) },
    inputTransformation = InputTransformation.maxLengthTrim(maxLength),
    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 14),
)

@Composable
private fun Page(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Column(Modifier.widthIn(max = 600.dp).fillMaxWidth(), Arrangement.spacedBy(16.dp), content = content)
}

@Composable
private fun Centered(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier = modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
    content = content,
)

@Composable
private fun Title(
    text: String,
) = Text(
    text = text,
    modifier = Modifier.semantics { heading() },
    style = MaterialTheme.typography.headlineSmall,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun Question(
    text: StringResource,
) = Text(stringResource(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)

@Composable
private fun Hint(
    text: StringResource,
) = Text(
    text = stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** From 1 to 5, as the server expects them. */
internal val MOODS = listOf(
    Res.string.mood_1, Res.string.mood_2, Res.string.mood_3, Res.string.mood_4, Res.string.mood_5,
)
internal val RATINGS = listOf(
    Res.string.rating_1, Res.string.rating_2, Res.string.rating_3, Res.string.rating_4, Res.string.rating_5,
)
private const val LOW_MOOD = 2
private const val SMALL = 0.55f
private const val IN_MILLIS = 4_000
private const val OUT_MILLIS = 6_000
