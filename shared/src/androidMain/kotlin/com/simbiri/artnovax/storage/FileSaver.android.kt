package com.simbiri.artnovax.storage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberFileSaver(
    onResult: (isSaved: Boolean) -> Unit,
): FileSaver {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    var waiting by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val content = waiting
        waiting = null
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            val isSaved = withContext(Dispatchers.IO) {
                try {
                    // Missing after Android closed the app while the user was choosing.
                    val stream = content?.let { context.contentResolver.openOutputStream(uri, "wt") }
                    stream?.use { it.write(content.encodeToByteArray()) }
                    stream != null
                } catch (_: Exception) {
                    false
                }
            }
            currentOnResult(isSaved)
        }
    }
    return remember(launcher) {
        FileSaver { name, content ->
            waiting = content
            launcher.launch(name)
        }
    }
}
