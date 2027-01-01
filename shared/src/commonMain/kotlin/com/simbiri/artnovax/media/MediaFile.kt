package com.simbiri.artnovax.media

import kotlinx.serialization.Serializable

/** A picture or recording that belongs to a session or to one of its steps. */
@Serializable
data class MediaFile(
    val id: String,
    /** The purpose, for example "SESSION_COVER". */
    val role: String,
    val mediaType: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** Identifies the content, also across versions of a session. */
    val sha256: String,
    /** For people who cannot see a picture. */
    val altText: String? = null,
    /** For people who cannot hear a recording. */
    val transcript: String? = null,
) {
    val isPicture: Boolean get() = mediaType == "IMAGE"

    /** Lines for painting, dark on white. */
    val isOutline: Boolean get() = isPicture && role == OUTLINE

    /** Leaves out formats that not every device can play. */
    val isAudio: Boolean get() = mediaType == "AUDIO" && AudioFormat.entries.any { it.mimeType == mimeType }

    companion object {
        const val OUTLINE = "OUTLINE"
    }
}

/** Where a file belongs. Drafts and published sessions have different addresses. */
data class MediaOwner(
    val sessionId: String,
    val isPublished: Boolean = true,
)

/** What the editor accepts. Android and Windows can both play it. */
enum class AudioFormat(
    val mimeType: String,
) {
    MP3("audio/mpeg"),

    /** What most phones record. */
    M4A("audio/mp4");

    companion object {
        /** Looks at the content, because names can be wrong. Null for everything else. */
        fun of(
            bytes: ByteArray,
        ): AudioFormat? {
            if (bytes.size < 12) return null
            val start = bytes.decodeToString(0, 3)
            val isMp3Frame = bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE6) == 0xE2
            return when {
                start == "ID3" || isMp3Frame -> MP3
                bytes.decodeToString(4, 8) == "ftyp" -> M4A
                else -> null
            }
        }
    }
}

/** A file that is ready to be sent. */
class NewMedia(
    val bytes: ByteArray,
    val mimeType: String,
) {
    val isPicture: Boolean get() = mimeType.startsWith("image/")
}

object MediaRules {
    const val MAX_AUDIO_BYTES = 50 * 1024 * 1024
    const val MAX_ALT_TEXT = 2_000
    const val MAX_TRANSCRIPT = 20_000

    /** Photos of new phones can be larger, but shrink before they are sent. */
    const val MAX_CHOSEN_BYTES = 60 * 1024 * 1024
}
