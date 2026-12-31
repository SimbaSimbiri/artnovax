package com.simbiri.artnovax.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.breathing.BreathingAnimation
import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.catalog.intensityOf
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.SavedCopyNote
import com.simbiri.artnovax.catalog.ui.label
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.editor.EditorRules
import com.simbiri.artnovax.editor.Gap
import com.simbiri.artnovax.editor.ManagedSession
import com.simbiri.artnovax.editor.ManagedStep
import com.simbiri.artnovax.editor.Stage
import com.simbiri.artnovax.editor.StageChange
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.media.MediaKind
import com.simbiri.artnovax.media.MediaOwner
import com.simbiri.artnovax.media.StepMedia
import com.simbiri.artnovax.player.ui.isDrawn
import com.simbiri.artnovax.resources.*
import com.simbiri.artnovax.video.StepVideo
import com.simbiri.artnovax.video.YouTubeVideo
import com.simbiri.artnovax.video.rememberStepVideoState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun EditorListScreen(
    model: EditorListViewModel,
    onOpen: (ManagedSession) -> Unit,
    onCreate: () -> Unit,
    onOpenReports: () -> Unit,
    onBack: () -> Unit,
) {
    // Also when coming back from a session, which has probably changed.
    LaunchedEffect(model) { model.load() }

    FormScreen(stringResource(Res.string.editor), onBack) {
        FormText(stringResource(Res.string.editor_text))
        if (model.rights.canCreate) Button(onClick = onCreate) { Text(stringResource(Res.string.editor_new)) }
        OutlinedButton(onClick = onOpenReports) { Text(stringResource(Res.string.reports)) }
        if (model.stages.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                model.stages.forEach { stage ->
                    FilterChip(
                        selected = model.stage == stage,
                        onClick = { model.toggle(stage) },
                        label = { Text(stringResource(stage.label)) },
                    )
                }
            }
        }
        when {
            model.sessions == null -> NothingToShow(model.loading, onRetry = model::load)
            model.sessions.isNullOrEmpty() && model.loading == Loading.DONE ->
                FormText(stringResource(Res.string.editor_none))
            else -> SavedCopyNote(model.loading, onRetry = model::load)
        }
        model.visibleSessions.forEach { session ->
            SessionRow(
                session = session,
                isMine = model.rights.isMine(session),
                needsDecision = model.rights.canDecide(session),
                onClick = { onOpen(session) },
            )
        }
    }
}

@Composable
private fun SessionRow(
    session: ManagedSession,
    isMine: Boolean,
    needsDecision: Boolean,
    onClick: () -> Unit,
) = Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
        if (needsDecision) Text(stringResource(Res.string.editor_please_review), style = MaterialTheme.typography.labelLarge)
        Text(session.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        SmallText(factsOf(session, session.moduleCount))
        if (!isMine) SmallText(stringResource(Res.string.editor_other_author))
    }
}

@Composable
fun EditorSessionScreen(
    model: EditorSessionViewModel,
    onEditInfo: () -> Unit,
    onAddStep: () -> Unit,
    onEditStep: (ManagedStep) -> Unit,
    /** Without a step for the cover. */
    onAddMedia: (step: ManagedStep?, kind: MediaKind) -> Unit,
    onAddOutline: (ManagedStep) -> Unit,
    onRevised: (newId: String) -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(model) { model.load() }
    val session = model.session

    FormScreen(session?.title ?: stringResource(Res.string.editor), onBack) {
        if (session == null || model.loading == Loading.GONE) {
            NothingToShow(model.loading, onRetry = model::load)
            return@FormScreen
        }
        val canEdit = model.rights.canEdit(session)

        FormText(factsOf(session, session.steps.size))
        SavedCopyNote(model.loading, onRetry = model::load)
        Info(session)
        if (canEdit) OutlinedButton(onClick = onEditInfo) { Text(stringResource(Res.string.editor_edit_info)) }

        val owner = MediaOwner(session.id, isPublished = false)
        if (canEdit || session.coverAsset != null) SectionTitle(Res.string.media_cover)
        session.coverAsset?.let { EditableMedia(owner, it, canEdit, model) }
        if (canEdit) {
            OutlinedButton(onClick = { onAddMedia(null, MediaKind.PICTURE) }) {
                Text(stringResource(if (session.coverAsset == null) Res.string.media_add_cover else Res.string.media_replace))
            }
        }

        SectionTitle(Res.string.session_steps)
        session.steps.forEachIndexed { index, step ->
            Step(index + 1, step) {
                step.assets.forEach { EditableMedia(owner, it, canEdit, model) }
                if (canEdit) {
                    MediaButtons(step, onAdd = { onAddMedia(step, it) }, onAddOutline = { onAddOutline(step) })
                    StepActions(index, session.steps.lastIndex, step, model, onEdit = { onEditStep(step) })
                }
            }
        }
        if (session.steps.isEmpty()) FormText(stringResource(Res.string.editor_no_steps))
        if (canEdit && session.steps.size < EditorRules.MAX_STEPS) {
            OutlinedButton(onClick = onAddStep) { Text(stringResource(Res.string.editor_add_step)) }
        }

        if (model.isBusy) FormText(stringResource(Res.string.editor_saving))
        FormMessage(model.error)
        StageActions(session, model, onRevised, onDeleted = onBack)
    }
}

/** Reviewers see the descriptions too, because some users only have those. */
@Composable
private fun EditableMedia(
    owner: MediaOwner,
    file: MediaFile,
    canEdit: Boolean,
    model: EditorSessionViewModel,
) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    var asksForRemoval by remember { mutableStateOf(false) }

    StepMedia(owner, listOf(file))
    file.altText?.let { SmallText(stringResource(Res.string.media_described, it)) }
    if (file.isAudio && file.transcript == null) SmallText(stringResource(Res.string.media_no_transcript))
    if (canEdit) {
        TextButton(onClick = { asksForRemoval = true }, enabled = !model.isBusy) {
            Text(
                stringResource(
                    when {
                        file.isOutline -> Res.string.outline_remove
                        file.isPicture -> Res.string.media_remove_picture
                        else -> Res.string.media_remove_audio
                    }
                )
            )
        }
    }
    if (asksForRemoval) {
        Question(
            title = stringResource(Res.string.media_remove_question),
            text = Res.string.editor_cannot_undo,
            confirm = Res.string.delete,
            onConfirm = { model.remove(file) },
            onClose = { asksForRemoval = false },
        )
    }
}

@Composable
private fun MediaButtons(
    step: ManagedStep,
    onAdd: (MediaKind) -> Unit,
    onAddOutline: () -> Unit,
) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    val hasPicture = step.assets.any { it.isPicture && !it.isOutline }
    val hasOutline = step.assets.any { it.isOutline }
    val hasAudio = step.assets.any { it.isAudio }

    TextButton(onClick = { onAdd(MediaKind.PICTURE) }) {
        Text(stringResource(if (hasPicture) Res.string.media_other_picture else Res.string.media_add_picture))
    }
    TextButton(onClick = { onAdd(MediaKind.AUDIO) }) {
        Text(stringResource(if (hasAudio) Res.string.media_other_audio else Res.string.media_add_audio))
    }
    if (Activity.entries.find { it.name == step.modality }?.isDrawn == true) {
        TextButton(onClick = onAddOutline) {
            Text(stringResource(if (hasOutline) Res.string.outline_replace else Res.string.outline_add))
        }
        SmallText(stringResource(Res.string.picture_floats))
    }
}

@Composable
private fun Info(
    session: ManagedSession,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    session.tagline?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    if (session.description.isNotBlank()) Text(session.description, style = MaterialTheme.typography.bodyLarge)
    // Shown as the server names them if this version does not know them.
    val goals = session.goalTags.map { name ->
        Goal.entries.find { it.name == name }?.let { stringResource(it.label) } ?: name
    }
    if (goals.isNotEmpty()) SmallText("${stringResource(Res.string.session_supports)}: ${goals.joinToString(" · ")}")
    val cautions = session.contraindications.map { name ->
        Caution.entries.find { it.name == name }?.let { stringResource(it.label) } ?: name
    }
    if (cautions.isNotEmpty()) SmallText(cautions.joinToString(" · "))
}

/** Shows every word, because reviewers have to read all of it. */
@Composable
private fun Step(
    number: Int,
    step: ManagedStep,
    actions: @Composable () -> Unit,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Text("$number. ${step.title}", style = MaterialTheme.typography.titleMedium)
        val activity = Activity.entries.find { it.name == step.modality } ?: Activity.OTHER
        SmallText(
            listOfNotNull(
                stringResource(activity.label),
                durationOf(step.estimatedDurationSeconds),
                if (step.isSkippable) stringResource(Res.string.step_optional) else null,
            ).joinToString(" · ")
        )
        if (step.instructions.isNotBlank()) Text(step.instructions, style = MaterialTheme.typography.bodyMedium)
        if (step.whyThisHelps.isNotBlank()) {
            Text(stringResource(Res.string.step_why, step.whyThisHelps), style = MaterialTheme.typography.bodyMedium)
        }
        if (step.goal.isNotBlank()) SmallText(stringResource(Res.string.editor_goal_is, step.goal))
        if (step.modality == Activity.BREATHING.name) BreathingAnimation(step.breathing ?: BreathingGuide.CALM, size = 200.dp)
        rememberStepVideoState(step.videoUrl?.let(YouTubeVideo::of))?.let { StepVideo(it) }
        actions()
    }
}

@Composable
private fun durationOf(
    seconds: Int,
): String? = when {
    seconds == 0 -> null
    seconds < 60 -> stringResource(Res.string.seconds, seconds)
    else -> stringResource(Res.string.minutes, (seconds + 30) / 60)
}

@Composable
private fun StepActions(
    index: Int,
    lastIndex: Int,
    step: ManagedStep,
    model: EditorSessionViewModel,
    onEdit: () -> Unit,
) {
    var asksForDeletion by remember { mutableStateOf(false) }

    FlowRow {
        TextButton(onClick = onEdit) { Text(stringResource(Res.string.edit)) }
        TextButton(onClick = { model.move(step, -1) }, enabled = index > 0 && !model.isBusy) {
            Text(stringResource(Res.string.move_up))
        }
        TextButton(onClick = { model.move(step, 1) }, enabled = index < lastIndex && !model.isBusy) {
            Text(stringResource(Res.string.move_down))
        }
        TextButton(onClick = { asksForDeletion = true }, enabled = !model.isBusy) {
            Text(stringResource(Res.string.delete))
        }
    }
    if (asksForDeletion) {
        Question(
            title = stringResource(Res.string.editor_delete_step, step.title),
            text = Res.string.editor_cannot_undo,
            confirm = Res.string.delete,
            onConfirm = { model.delete(step) },
            onClose = { asksForDeletion = false },
        )
    }
}

/** What can happen to the session as a whole. */
@Composable
private fun StageActions(
    session: ManagedSession,
    model: EditorSessionViewModel,
    onRevised: (newId: String) -> Unit,
    onDeleted: () -> Unit,
) {
    var question by remember { mutableStateOf<StringResource?>(null) }
    val rights = model.rights
    val isMine = rights.isMine(session)

    if (rights.canEdit(session)) {
        val gaps = EditorRules.gapsOf(session)
        if (gaps.isNotEmpty()) {
            SectionTitle(Res.string.editor_missing)
            Column { gaps.forEach { FormText("• ${textOf(it)}") } }
        } else {
            FormText(stringResource(Res.string.editor_ready))
        }
        Button(onClick = { model.change(StageChange.SUBMIT) }, enabled = gaps.isEmpty() && !model.isBusy) {
            Text(stringResource(Res.string.editor_submit))
        }
        TextButton(onClick = { question = Res.string.editor_delete_draft }, enabled = !model.isBusy) {
            Text(stringResource(Res.string.editor_delete_draft), color = MaterialTheme.colorScheme.error)
        }
    }
    if (session.stage == Stage.IN_REVIEW && isMine) FormText(stringResource(Res.string.editor_waiting))
    if (rights.canDecide(session)) {
        FormText(stringResource(Res.string.editor_decide))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { question = Res.string.editor_publish }, enabled = !model.isBusy) {
                Text(stringResource(Res.string.editor_publish))
            }
            OutlinedButton(onClick = { model.change(StageChange.RETURN) }, enabled = !model.isBusy) {
                Text(stringResource(Res.string.editor_return))
            }
        }
    }
    if (rights.canRevise(session)) {
        FormText(stringResource(Res.string.editor_revise_text))
        OutlinedButton(onClick = { model.revise(onRevised) }, enabled = !model.isBusy) {
            Text(stringResource(Res.string.editor_revise))
        }
    }
    if (rights.canArchive(session)) {
        TextButton(onClick = { question = Res.string.editor_archive }, enabled = !model.isBusy) {
            Text(stringResource(Res.string.editor_archive))
        }
    }

    question?.let { action ->
        Question(
            title = "${stringResource(action)}?",
            text = when (action) {
                Res.string.editor_publish -> Res.string.editor_publish_text
                Res.string.editor_archive -> Res.string.editor_archive_text
                else -> Res.string.editor_cannot_undo
            },
            confirm = action,
            onConfirm = {
                when (action) {
                    Res.string.editor_publish -> model.change(StageChange.PUBLISH)
                    Res.string.editor_archive -> model.change(StageChange.ARCHIVE)
                    else -> model.deleteDraft(onDeleted)
                }
            },
            onClose = { question = null },
        )
    }
}

@Composable
private fun factsOf(
    session: ManagedSession,
    steps: Int,
): String = listOfNotNull(
    session.stage?.let { stringResource(it.label) } ?: session.status,
    if (session.version > 1) stringResource(Res.string.editor_version, session.version) else null,
    intensityOf(session.intensity)?.let { stringResource(it.label) },
    pluralStringResource(Res.plurals.steps, steps, steps),
    if (session.estimatedDurationMinutes > 0) stringResource(Res.string.minutes, session.estimatedDurationMinutes) else null,
).joinToString(" · ")

@Composable
private fun textOf(
    gap: Gap,
): String = when (gap) {
    Gap.NoDescription -> stringResource(Res.string.gap_description)
    Gap.NoGoal -> stringResource(Res.string.gap_goal)
    Gap.WrongStepCount -> stringResource(Res.string.gap_steps, EditorRules.MIN_STEPS, EditorRules.MAX_STEPS)
    Gap.NoHoldingCaution -> stringResource(Res.string.gap_holding, stringResource(Res.string.caution_breath_holding))
    Gap.TooLong -> stringResource(Res.string.gap_too_long)
    is Gap.UnfinishedStep -> stringResource(Res.string.gap_step, gap.number)
}

private val Stage.label: StringResource
    get() = when (this) {
        Stage.DRAFT -> Res.string.stage_draft
        Stage.IN_REVIEW -> Res.string.stage_in_review
        Stage.PUBLISHED -> Res.string.stage_published
        Stage.ARCHIVED -> Res.string.stage_archived
    }

@Composable
internal fun SectionTitle(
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
