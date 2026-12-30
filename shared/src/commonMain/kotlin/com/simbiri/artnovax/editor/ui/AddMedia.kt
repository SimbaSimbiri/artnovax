package com.simbiri.artnovax.editor.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.account.ui.FormViewModel
import com.simbiri.artnovax.account.ui.SubmitButton
import com.simbiri.artnovax.account.ui.trimmed
import com.simbiri.artnovax.media.AudioFormat
import com.simbiri.artnovax.media.MediaKind
import com.simbiri.artnovax.media.MediaRepository
import com.simbiri.artnovax.media.MediaRules
import com.simbiri.artnovax.media.NewMedia
import com.simbiri.artnovax.media.preparePicture
import com.simbiri.artnovax.media.rememberFilePicker
import com.simbiri.artnovax.media.sizeText
import com.simbiri.artnovax.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/** Adds the cover when [stepId] is null. */
class AddMediaViewModel(
    private val repository: MediaRepository,
    private val sessionId: String,
    private val stepId: String?,
    val kind: MediaKind,
) : FormViewModel() {
    /** Describes the picture, or has the words of the recording. */
    val description = TextFieldState()
    var media by mutableStateOf<NewMedia?>(null)
        private set
    var preview by mutableStateOf<ImageBitmap?>(null)
        private set

    /** Why the chosen file cannot be used. */
    var problem by mutableStateOf<StringResource?>(null)
        private set
    var isPreparing by mutableStateOf(false)
        private set
    var isSaved by mutableStateOf(false)
        private set

    val needsDescription get() = kind == MediaKind.PICTURE && description.text.isBlank()

    fun choose(bytes: ByteArray?) {
        problem = null
        media = null
        preview = null
        isPreparing = true
        viewModelScope.launch {
            val chosen = bytes?.let { withContext(Dispatchers.Default) { prepare(it) } }
            preview = chosen?.takeIf { it.isPicture }?.let { withContext(Dispatchers.Default) { it.bytes.decodeToImageBitmap() } }
            media = chosen
            if (chosen == null) {
                problem = if (kind == MediaKind.PICTURE) Res.string.mistake_picture else Res.string.mistake_audio
            }
            isPreparing = false
        }
    }

    fun upload() {
        val chosen = media
        if (chosen == null && problem == null) problem = Res.string.mistake_no_file
        send(chosen != null && !needsDescription) {
            val words = description.trimmed.ifEmpty { null }
            val result = repository.upload(
                sessionId = sessionId,
                stepId = stepId,
                media = checkNotNull(chosen),
                altText = words.takeIf { kind == MediaKind.PICTURE },
                transcript = words.takeIf { kind == MediaKind.AUDIO },
            )
            isSaved = result.isSuccessOrShown()
        }
    }

    private fun prepare(
        bytes: ByteArray,
    ): NewMedia? = when (kind) {
        MediaKind.PICTURE -> preparePicture(bytes)?.let { NewMedia(it, "image/jpeg") }
        MediaKind.AUDIO -> AudioFormat.of(bytes)
            ?.takeIf { bytes.size <= MediaRules.MAX_AUDIO_BYTES }
            ?.let { NewMedia(bytes, it.mimeType) }
    }
}

@Composable
fun AddMediaScreen(
    model: AddMediaViewModel,
    isCover: Boolean,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(model.isSaved) { if (model.isSaved) onSaved() }
    val picker = rememberFilePicker(model.kind, model::choose)
    val isPicture = model.kind == MediaKind.PICTURE
    val title = when {
        isCover -> Res.string.media_cover
        isPicture -> Res.string.media_picture
        else -> Res.string.media_audio
    }

    FormScreen(stringResource(title), onBack) {
        FormText(stringResource(if (isPicture) Res.string.media_picture_text else Res.string.media_audio_text))
        FormText(stringResource(Res.string.media_rights))
        OutlinedButton(onClick = picker::pick, enabled = !model.isBusy && !model.isPreparing) {
            Text(stringResource(if (model.media == null) Res.string.media_choose else Res.string.media_choose_other))
        }
        if (model.isPreparing) FormText(stringResource(Res.string.media_preparing))
        FormMessage(model.problem)
        model.preview?.let {
            Image(it, contentDescription = null, Modifier.heightIn(max = 280.dp).clip(MaterialTheme.shapes.medium))
        }
        model.media?.let { FormText(stringResource(Res.string.media_chosen, sizeText(it.bytes.size.toLong()))) }
        EditorField(
            state = model.description,
            label = if (isPicture) Res.string.media_alt_text else Res.string.media_transcript,
            maxLength = if (isPicture) MediaRules.MAX_ALT_TEXT else MediaRules.MAX_TRANSCRIPT,
            lines = 3,
            hint = if (isPicture) Res.string.media_alt_text_hint else Res.string.media_transcript_hint,
            mistake = Res.string.mistake_required.takeIf { model.showsMistakes && model.needsDescription },
        )
        FormMessage(model.error)
        if (model.isBusy) FormText(stringResource(Res.string.media_uploading))
        SubmitButton(Res.string.media_upload, model.isBusy, onClick = model::upload)
    }
}
