package com.simbiri.artnovax.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

@Composable
actual fun rememberFilePicker(
    kind: MediaKind,
    onPicked: (bytes: ByteArray?) -> Unit,
): FilePicker {
    val currentOnPicked by rememberUpdatedState(onPicked)
    val choose = LocalFileChooser.current

    return remember(kind, choose) {
        FilePicker {
            choose(kind)?.let { chosen ->
                currentOnPicked(
                    try {
                        chosen.takeIf { it.length() <= MediaRules.MAX_CHOSEN_BYTES }?.readBytes()
                    } catch (_: IOException) {
                        null
                    }
                )
            }
        }
    }
}

/** Tests cannot use the dialog of Windows. */
internal val LocalFileChooser = staticCompositionLocalOf<(MediaKind) -> File?> { ::chooseWithDialog }

/** Null when the user closed the dialog. */
private fun chooseWithDialog(
    kind: MediaKind,
): File? {
    val dialog = FileDialog(null as Frame?, null, FileDialog.LOAD).apply {
        // Windows shows only files with these endings.
        file = if (kind == MediaKind.PICTURE) "*.jpg;*.jpeg;*.png;*.webp" else "*.mp3;*.m4a"
        isVisible = true
    }
    return dialog.file?.let { File(dialog.directory, it) }
}
