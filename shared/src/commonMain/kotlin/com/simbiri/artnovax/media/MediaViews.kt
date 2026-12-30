package com.simbiri.artnovax.media

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/** Null where nothing can be loaded, for example in tests of single screens. */
val LocalMedia = staticCompositionLocalOf<MediaRepository?> { null }

@Composable
fun MediaPicture(
    owner: MediaOwner,
    file: MediaFile,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 320.dp,
) {
    val media = LocalMedia.current ?: return
    var picture by remember(file.sha256) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(file.sha256) { mutableStateOf(Loading.RUNNING) }
    var attempt by remember(file.sha256) { mutableIntStateOf(0) }

    LaunchedEffect(file.sha256, attempt) {
        loading = Loading.RUNNING
        val result = media.load(owner, file)
        if (result is ApiResult.Success) picture = readPicture(result.data)
        loading = if (result is ApiResult.Success && picture == null) Loading.FAILED else result.toLoading()
    }

    Box(modifier.fillMaxWidth().heightIn(max = maxHeight), contentAlignment = Alignment.Center) {
        val shown = picture
        when {
            shown != null -> Image(
                bitmap = shown,
                contentDescription = file.altText,
                modifier = Modifier.clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Fit,
            )
            loading == Loading.RUNNING -> CircularProgressIndicator(Modifier.padding(24.dp))
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The words help while the picture is missing.
                file.altText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                FormMessage(if (loading == Loading.OFFLINE) Res.string.error_offline else Res.string.media_failed)
                TextButton(onClick = { attempt++ }) { Text(stringResource(Res.string.try_again)) }
            }
        }
    }
}

/** Loads the recording only when the user wants to hear it, because it can be large. */
@Composable
fun AudioControl(
    owner: MediaOwner,
    file: MediaFile,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val media = LocalMedia.current ?: return@Surface
    val scope = rememberCoroutineScope()
    val kept by media.kept.collectAsState()
    var sound by remember(file.sha256) { mutableStateOf<Sound?>(null) }
    var loading by remember(file.sha256) { mutableStateOf<Loading?>(null) }
    var isPlaying by remember(file.sha256) { mutableStateOf(false) }
    // Survives turning the screen and pausing the session.
    var position by rememberSaveable(file.sha256) { mutableLongStateOf(0) }
    var isTranscriptShown by rememberSaveable(file.sha256) { mutableStateOf(false) }

    val opened = sound
    DisposableEffect(opened) { onDispose { opened?.close() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { sound?.pause() }
    LaunchedEffect(sound) {
        val current = sound ?: return@LaunchedEffect
        while (true) {
            position = current.positionMillis
            isPlaying = current.isPlaying
            delay(ASK_EVERY_MILLIS)
        }
    }

    fun toggle() {
        val current = sound
        when {
            current == null -> {
                if (loading == Loading.RUNNING) return
                loading = Loading.RUNNING
                scope.launch {
                    val result = media.load(owner, file)
                    // Opened even when the user has just left, so that it can be closed.
                    val new = (result as? ApiResult.Success)?.let {
                        withContext(Dispatchers.Default + NonCancellable) { openSound(it.data) }
                    }
                    if (!isActive) return@launch new?.close() ?: Unit
                    loading = if (result is ApiResult.Success && new == null) Loading.GONE else result.toLoading()
                    if (new != null) {
                        if (position in 1 until new.durationMillis - END_MILLIS) new.seekTo(position)
                        new.play()
                    }
                    sound = new
                }
            }
            current.isPlaying -> current.pause()
            else -> current.play()
        }
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        val current = sound
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = ::toggle, enabled = loading != Loading.RUNNING) {
                Text(
                    when {
                        loading == Loading.RUNNING -> stringResource(Res.string.audio_loading)
                        isPlaying -> stringResource(Res.string.audio_pause)
                        file.sha256 in kept || current != null -> stringResource(Res.string.audio_play)
                        else -> stringResource(Res.string.audio_play_size, sizeText(file.sizeBytes))
                    }
                )
            }
            if (current != null) {
                Text(
                    text = "${timeText(position)} / ${timeText(current.durationMillis)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (current != null) {
            val label = stringResource(Res.string.audio_position)
            Slider(
                value = position.toFloat(),
                onValueChange = {
                    position = it.toLong()
                    current.seekTo(position)
                },
                modifier = Modifier.semantics { contentDescription = label },
                valueRange = 0f..current.durationMillis.coerceAtLeast(1).toFloat(),
            )
        }
        when (loading) {
            Loading.OFFLINE -> FormMessage(Res.string.error_offline)
            // The file is there, but this device cannot play it.
            Loading.GONE -> FormMessage(Res.string.audio_unsupported)
            Loading.FAILED -> FormMessage(Res.string.media_failed)
            else -> Unit
        }
        file.transcript?.takeIf { it.isNotBlank() }?.let { transcript ->
            TextButton(onClick = { isTranscriptShown = !isTranscriptShown }) {
                Text(stringResource(if (isTranscriptShown) Res.string.audio_hide_text else Res.string.audio_show_text))
            }
            if (isTranscriptShown) Text(transcript, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Pictures and recordings of a step. With [isCompact] pictures open in front, which leaves room for drawing. */
@Composable
fun StepMedia(
    owner: MediaOwner,
    files: List<MediaFile>,
    isCompact: Boolean = false,
) {
    files.filter { it.isPicture }.forEach { picture ->
        if (isCompact) PictureButton(owner, picture) else MediaPicture(owner, picture)
    }
    files.filter { it.isAudio }.forEach { AudioControl(owner, it) }
}

@Composable
private fun PictureButton(
    owner: MediaOwner,
    picture: MediaFile,
) {
    var isOpen by rememberSaveable(picture.sha256) { mutableStateOf(false) }

    OutlinedButton(onClick = { isOpen = true }) { Text(stringResource(Res.string.picture_show)) }
    if (isOpen) {
        Dialog(onDismissRequest = { isOpen = false }) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MediaPicture(owner, picture, maxHeight = 560.dp)
                    TextButton(onClick = { isOpen = false }) { Text(stringResource(Res.string.close)) }
                }
            }
        }
    }
}

/** Offers to load everything before the user goes offline. */
@Composable
fun KeepOffline(
    owner: MediaOwner,
    files: List<MediaFile>,
) {
    val media = LocalMedia.current ?: return
    if (files.isEmpty()) return
    val scope = rememberCoroutineScope()
    val kept by media.kept.collectAsState()
    var loaded by remember(files) { mutableIntStateOf(0) }
    var loading by remember(files) { mutableStateOf<Loading?>(null) }
    val missing = files.filter { it.sha256 !in kept }

    Column {
        when {
            missing.isEmpty() -> Text(
                text = stringResource(Res.string.media_kept),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            loading == Loading.RUNNING -> Text(
                text = stringResource(Res.string.media_keeping, loaded, files.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            else -> OutlinedButton(
                onClick = {
                    loading = Loading.RUNNING
                    scope.launch { loading = media.loadAll(owner, files) { loaded = it }.toLoading() }
                },
            ) { Text(stringResource(Res.string.media_keep, sizeText(missing.sumOf { it.sizeBytes }))) }
        }
        when (loading) {
            Loading.OFFLINE -> FormMessage(Res.string.error_offline)
            Loading.FAILED, Loading.GONE -> FormMessage(Res.string.media_failed)
            else -> Unit
        }
    }
}

private suspend fun readPicture(
    path: String,
): ImageBitmap? = withContext(Dispatchers.Default) {
    try {
        SystemFileSystem.source(Path(path)).buffered().use { it.readByteArray() }.decodeToImageBitmap()
    } catch (_: Exception) {
        // Damaged, or a format that this device does not know.
        null
    }
}

/** At least 0.1, because "0 MB" would look like a mistake. */
internal fun sizeText(
    bytes: Long,
): String {
    val tenths = ((bytes * 10 + MEGABYTE / 2) / MEGABYTE).coerceAtLeast(1)
    return if (tenths >= 100) "${(tenths + 5) / 10} MB" else "${tenths / 10}.${tenths % 10} MB"
}

internal fun timeText(
    millis: Long,
): String = "${millis / 60_000}:${(millis / 1_000 % 60).toString().padStart(2, '0')}"

private const val MEGABYTE = 1024L * 1024
private const val ASK_EVERY_MILLIS = 200L

/** Closer to the end, a recording starts again. */
private const val END_MILLIS = 1_000L
