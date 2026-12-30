package com.simbiri.artnovax.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.video_from_youtube
import com.simbiri.artnovax.resources.video_hide
import com.simbiri.artnovax.resources.video_open_youtube
import com.simbiri.artnovax.resources.video_watch
import org.jetbrains.compose.resources.stringResource

/** Whether [VideoPlayer] works on this platform. Otherwise videos open in the browser. */
expect val playsVideosInApp: Boolean

/** Starts at once. Removing it from the screen stops the video. */
@Composable
expect fun VideoPlayer(
    video: YouTubeVideo,
    modifier: Modifier,
)

/**
 * Offers a video. Nothing is loaded from YouTube before the user asks for it,
 * because YouTube then learns about them.
 */
@Composable
fun StepVideo(
    video: YouTubeVideo,
) {
    val uriHandler = LocalUriHandler.current
    val openOutside = {
        try {
            uriHandler.openUri(video.address)
        } catch (_: IllegalArgumentException) {
            // Nothing on this device opens websites.
        }
    }
    var isOpen by rememberSaveable(video.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isOpen) {
            VideoPlayer(
                video = video,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(Res.string.video_hide)) }
                TextButton(onClick = openOutside) {
                    Text(stringResource(Res.string.video_open_youtube))
                }
            }
        } else {
            OutlinedButton(onClick = { if (playsVideosInApp) isOpen = true else openOutside() }) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Text(stringResource(Res.string.video_watch))
            }
            Text(
                text = stringResource(Res.string.video_from_youtube),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
