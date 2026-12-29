package com.simbiri.artnovax.storage

import androidx.compose.runtime.Composable

/** Lets the user choose where to keep a file. */
fun interface FileSaver {
    fun save(
        name: String,
        content: String,
    )
}

/** [onResult] is not called when the user changes their mind. */
@Composable
expect fun rememberFileSaver(
    onResult: (isSaved: Boolean) -> Unit,
): FileSaver
