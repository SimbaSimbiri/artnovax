package com.simbiri.artnovax.media

import androidx.compose.runtime.Composable

/** In lower case. */
internal expect fun sha256Of(bytes: ByteArray): String

/**
 * Turns any picture into a JPEG that is not larger than needed. Details such
 * as the place where a photo was taken get lost on purpose. Null when the
 * [bytes] are not a picture.
 */
internal expect fun preparePicture(bytes: ByteArray): ByteArray?

internal const val MAX_PICTURE_SIDE = 2_048
internal const val PICTURE_QUALITY = 85

/** Where media is kept while the app has no folder of its own. */
internal expect fun temporaryFolder(): String

enum class MediaKind { PICTURE, AUDIO }

fun interface FilePicker {
    fun pick()
}

/** [onPicked] gets null for files that cannot be read or are far too large. It is not called when the user changes their mind. */
@Composable
expect fun rememberFilePicker(
    kind: MediaKind,
    onPicked: (bytes: ByteArray?) -> Unit,
): FilePicker

/** Plays one recording. All functions must be called from the main thread. */
internal interface Sound {
    val isPlaying: Boolean
    val positionMillis: Long
    val durationMillis: Long

    /** Starts again after the end. */
    fun play()

    fun pause()

    fun seekTo(millis: Long)

    fun close()
}

/** Null when this device cannot play the file. May take a moment. */
internal expect fun openSound(path: String): Sound?
