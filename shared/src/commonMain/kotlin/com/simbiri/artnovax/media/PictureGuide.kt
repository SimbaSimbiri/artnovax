package com.simbiri.artnovax.media

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.drawing.Outline
import com.simbiri.artnovax.resources.*
import com.simbiri.artnovax.video.FloatingWindow
import com.simbiri.artnovax.video.WindowPlace
import com.simbiri.artnovax.video.WindowShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import org.jetbrains.compose.resources.stringResource

/** A picture that stays in sight while the user draws. Open from the start. */
class PictureWindowState(
    val file: MediaFile,
    isOpen: Boolean = true,
    val place: WindowPlace = WindowPlace(),
) {
    var isOpen by mutableStateOf(isOpen)
}

/** Survives turning the screen and pausing the session. */
@Composable
fun rememberPictureWindowState(
    file: MediaFile?,
): PictureWindowState? {
    if (file == null) return null
    val saver = listSaver<PictureWindowState, Any>(
        save = { listOf(it.isOpen, it.place.left, it.place.top, it.place.width) },
        restore = { PictureWindowState(file, it[0] as Boolean, WindowPlace(it[1] as Float, it[2] as Float, it[3] as Float)) },
    )
    return rememberSaveable(file.sha256, saver = saver) { PictureWindowState(file) }
}

/** Brings the picture back. */
@Composable
fun ShowPictureButton(
    state: PictureWindowState,
) {
    if (!state.isOpen) OutlinedButton(onClick = { state.isOpen = true }) { Text(stringResource(Res.string.picture_show)) }
}

/** Lets the user move the picture and change its size, like a video. */
@Composable
fun FloatingPicture(
    owner: MediaOwner,
    state: PictureWindowState,
) {
    if (!state.isOpen) return
    val loaded = rememberLoaded(owner, state.file, ::readPicture) ?: return
    val picture = loaded.value
    val ratio = if (picture == null) 1f else (picture.width / picture.height.toFloat()).coerceIn(0.5f, 2.5f)

    FloatingWindow(
        place = state.place,
        onClose = { state.isOpen = false },
        shape = WindowShape(ratio, minWidth = 144f, firstShare = 0.35f),
        closeLabel = Res.string.picture_hide,
        resizeLabel = Res.string.picture_resize,
        isMovedByContent = true,
    ) { modifier ->
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
            when {
                picture != null -> Image(picture, state.file.altText, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                loaded.loading == Loading.RUNNING -> CircularProgressIndicator()
                else -> Column(Modifier.padding(8.dp).verticalScroll(rememberScrollState())) { LoadingFailed(loaded) }
            }
        }
    }
}

/** Null without a [file], and until it is ready. [Loaded.loading] then says why. */
@Composable
internal fun rememberOutline(
    owner: MediaOwner,
    file: MediaFile?,
): Loaded<Outline>? {
    if (file == null) return null
    return rememberLoaded(owner, file) { path ->
        readFile(path) { Outline(pictureOf(linesOf(readPixels(it))), file.altText) }
    }
}

@Composable
internal fun LoadingFailed(
    loaded: Loaded<*>,
) {
    FormMessage(if (loaded.loading == Loading.OFFLINE) Res.string.error_offline else Res.string.media_failed)
    TextButton(onClick = loaded.retry) { Text(stringResource(Res.string.try_again)) }
}

/** Null for a file that is damaged or that this device does not know. */
internal suspend fun <T : Any> readFile(
    path: String,
    read: (ByteArray) -> T,
): T? = withContext(Dispatchers.Default) {
    try {
        read(SystemFileSystem.source(Path(path)).buffered().use { it.readByteArray() })
    } catch (_: Exception) {
        null
    }
}
