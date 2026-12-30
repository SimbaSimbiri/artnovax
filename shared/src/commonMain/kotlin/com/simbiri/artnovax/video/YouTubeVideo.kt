package com.simbiri.artnovax.video

/** The 11 characters that YouTube uses for a video. Everything else is refused. */
class YouTubeVideo private constructor(
    val id: String,
) {
    val address: String get() = "https://www.youtube.com/watch?v=$id"

    /** Shows only the video, without the other videos around it on YouTube. */
    val page: String get() = "https://artnovax.org/app/video/$id"

    companion object {
        private val LINK = Regex(
            "https://(?:(?:www\\.|m\\.)?youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|live/|embed/)|youtu\\.be/)" +
                "([A-Za-z0-9_-]{11})(?:[?&#/].*)?"
        )

        /** Null when the [link] does not lead to a single video. */
        fun of(
            link: String,
        ): YouTubeVideo? = LINK.matchEntire(link.trim())?.let { YouTubeVideo(it.groupValues[1]) }
    }
}
