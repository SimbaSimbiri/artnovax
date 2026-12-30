package com.simbiri.artnovax.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Desktop windows have no built-in browser. */
actual val playsVideosInApp: Boolean = false

@Composable
actual fun VideoPlayer(
    video: YouTubeVideo,
    fromSeconds: Int,
    events: VideoEvents,
    modifier: Modifier,
) = Unit
