package com.simbiri.artnovax.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

@Composable
actual fun rememberFilePicker(
    kind: MediaKind,
    onPicked: (bytes: ByteArray?) -> Unit,
): FilePicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)

    // Needs no permission, because the user chooses each file.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use(::readLimited)
                } catch (_: Exception) {
                    null
                }
            }
            currentOnPicked(bytes)
        }
    }
    return remember(launcher, kind) {
        FilePicker { launcher.launch(if (kind == MediaKind.PICTURE) "image/*" else "audio/*") }
    }
}

/** The size is not always known before. */
private fun readLimited(
    stream: InputStream,
): ByteArray? {
    val content = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val count = stream.read(buffer)
        if (count < 0) return content.toByteArray()
        if (content.size() + count > MediaRules.MAX_CHOSEN_BYTES) return null
        content.write(buffer, 0, count)
    }
}
