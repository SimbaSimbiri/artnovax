package com.simbiri.artnovax.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.account.ui.SubmitButton
import com.simbiri.artnovax.breathing.BreathingChoices
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.Intensity
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.label
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.editor.ACTIVITY_CHOICES
import com.simbiri.artnovax.editor.EditorRules
import com.simbiri.artnovax.editor.GOAL_CHOICES
import com.simbiri.artnovax.privacy.Choice
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [onSaved] gets the ID of a new draft, or null when an old one was changed. */
@Composable
fun SessionInfoScreen(
    model: SessionInfoViewModel,
    isNew: Boolean,
    onSaved: (createdId: String?) -> Unit,
    onBack: () -> Unit,
) = EditorForm(
    title = if (isNew) Res.string.editor_new else Res.string.editor_edit_info,
    model = model,
    onRetry = model::load,
    onSaved = { onSaved(model.createdId) },
    onBack = onBack,
) {
    EditorField(
        state = model.title,
        label = Res.string.editor_title,
        maxLength = EditorRules.MAX_TITLE,
        mistake = Res.string.mistake_title.takeIf { model.showsMistakes && !model.isTitleValid },
    )
    EditorField(model.tagline, Res.string.editor_tagline, EditorRules.MAX_TAGLINE, hint = Res.string.editor_tagline_hint)
    EditorField(model.description, Res.string.editor_description, EditorRules.MAX_DESCRIPTION, lines = 3)

    SectionTitle(Res.string.session_supports)
    Chips(GOAL_CHOICES, isChosen = { it.name in model.goals }, labelOf = { it.label }, onChoose = model::toggle)

    SectionTitle(Res.string.editor_intensity)
    Chips(Intensity.entries, isChosen = { it.name == model.intensity }, { it.label }, model::choose, isSingle = true)

    SectionTitle(Res.string.session_good_to_know)
    FormText(stringResource(Res.string.editor_cautions_text))
    Column {
        Caution.entries.forEach { caution ->
            Choice(caution.label, isChosen = caution.name in model.cautions, Role.Checkbox) { model.toggle(caution) }
        }
    }
}

@Composable
fun StepScreen(
    model: StepViewModel,
    isNew: Boolean,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) = EditorForm(
    title = if (isNew) Res.string.editor_add_step else Res.string.editor_edit_step,
    model = model,
    onRetry = model::load,
    onSaved = onSaved,
    onBack = onBack,
) {
    EditorField(
        state = model.title,
        label = Res.string.editor_title,
        maxLength = EditorRules.MAX_TITLE,
        mistake = Res.string.mistake_title.takeIf { model.showsMistakes && !model.isTitleValid },
    )
    SectionTitle(Res.string.editor_activity)
    Chips(ACTIVITY_CHOICES, isChosen = { it.name == model.activity }, { it.label }, model::choose, isSingle = true)
    if (model.isBreathing) {
        SectionTitle(Res.string.breathing_rhythm)
        BreathingChoices(model.breathing) { model.breathing = it }
    }

    EditorField(
        state = model.instructions,
        label = Res.string.editor_instructions,
        maxLength = EditorRules.MAX_INSTRUCTIONS,
        lines = 4,
        hint = Res.string.editor_instructions_hint,
    )
    EditorField(
        state = model.whyThisHelps,
        label = Res.string.editor_why,
        maxLength = EditorRules.MAX_WHY,
        lines = 2,
        hint = Res.string.editor_why_hint,
    )
    EditorField(
        state = model.goal,
        label = Res.string.editor_goal,
        maxLength = EditorRules.MAX_STEP_GOAL,
        hint = Res.string.editor_goal_hint,
        lines = 2,
    )
    EditorField(
        state = model.minutes,
        label = Res.string.editor_minutes,
        maxLength = 2,
        keyboardType = KeyboardType.Number,
        mistake = Res.string.mistake_minutes.takeIf { model.showsMistakes && !model.isTimeValid },
    )
    EditorField(
        state = model.videoLink,
        label = Res.string.editor_video,
        maxLength = 300,
        keyboardType = KeyboardType.Uri,
        hint = Res.string.editor_video_hint,
        mistake = Res.string.mistake_video.takeIf { model.showsMistakes && !model.isVideoValid },
    )
    Choice(Res.string.editor_skippable, model.isSkippable, Role.Switch) { model.isSkippable = it }
}

/** Asks before anything that was typed gets lost. */
@Composable
private fun EditorForm(
    title: StringResource,
    model: EditorFormViewModel<*>,
    onRetry: () -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    fields: @Composable () -> Unit,
) {
    var asksToLeave by remember { mutableStateOf(false) }
    LaunchedEffect(model.isSaved) { if (model.isSaved) onSaved() }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = model.hasChanges,
        onBackCompleted = { asksToLeave = true },
    )

    FormScreen(stringResource(title), onBack = { if (model.hasChanges) asksToLeave = true else onBack() }) {
        if (model.loading != Loading.DONE) {
            NothingToShow(model.loading, onRetry)
        } else {
            fields()
            FormMessage(model.error)
            SubmitButton(Res.string.save, model.isBusy, onClick = { model.save() })
        }
    }
    if (asksToLeave) {
        Question(
            title = stringResource(Res.string.editor_leave),
            text = Res.string.editor_leave_text,
            confirm = Res.string.editor_leave_confirm,
            onConfirm = onBack,
            onClose = { asksToLeave = false },
        )
    }
}

@Composable
internal fun EditorField(
    state: TextFieldState,
    label: StringResource,
    maxLength: Int,
    lines: Int = 1,
    hint: StringResource? = null,
    mistake: StringResource? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) = OutlinedTextField(
    state = state,
    modifier = Modifier.fillMaxWidth(),
    label = { Text(stringResource(label)) },
    supportingText = (mistake ?: hint)?.let { { Text(stringResource(it)) } },
    isError = mistake != null,
    inputTransformation = InputTransformation.maxLength(maxLength),
    lineLimits = if (lines == 1) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(lines, 14),
    keyboardOptions = KeyboardOptions(
        capitalization = if (keyboardType == KeyboardType.Text) {
            KeyboardCapitalization.Sentences
        } else {
            KeyboardCapitalization.None
        },
        keyboardType = keyboardType,
    ),
)

@Composable
private fun <T> Chips(
    choices: List<T>,
    isChosen: (T) -> Boolean,
    labelOf: (T) -> StringResource,
    onChoose: (T) -> Unit,
    isSingle: Boolean = false,
) = FlowRow(
    modifier = if (isSingle) Modifier.selectableGroup() else Modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    choices.forEach { choice ->
        FilterChip(
            selected = isChosen(choice),
            onClick = { onChoose(choice) },
            label = { Text(stringResource(labelOf(choice))) },
        )
    }
}
