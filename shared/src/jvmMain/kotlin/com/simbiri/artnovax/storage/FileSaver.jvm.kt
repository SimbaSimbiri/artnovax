package com.simbiri.artnovax.storage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

@Composable
actual fun rememberFileSaver(
    onResult: (isSaved: Boolean) -> Unit,
): FileSaver {
    val currentOnResult by rememberUpdatedState(onResult)

    return remember {
        FileSaver { name, content ->
            val dialog = FileDialog(null as Frame?, null, FileDialog.SAVE).apply {
                file = name
                isVisible = true
            }
            // Null when the user closed the dialog.
            dialog.file?.let { chosen ->
                currentOnResult(
                    try {
                        File(dialog.directory, chosen).writeText(content)
                        true
                    } catch (_: IOException) {
                        false
                    }
                )
            }
        }
    }
}
