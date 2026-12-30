package com.simbiri.artnovax.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.error_offline
import com.simbiri.artnovax.resources.video_from_youtube
import com.simbiri.artnovax.resources.video_hide
import com.simbiri.artnovax.resources.video_leave
import com.simbiri.artnovax.resources.video_leave_confirm
import com.simbiri.artnovax.resources.video_leave_text
import com.simbiri.artnovax.resources.video_stay
import com.simbiri.artnovax.resources.video_watch
import org.jetbrains.compose.resources.stringResource

/** Whether [VideoPlayer] works on this platform. Otherwise videos open in the browser. */
expect val playsVideosInApp: Boolean

/** What a [VideoPlayer] tells the app. */
class VideoEvents(
    val onProgress: (seconds: Int) -> Unit,
    /** Before YouTube suggests other videos. */
    val onEnded: () -> Unit,
    val onFailed: () -> Unit,
    /** The user touched something in the player that leads out of the app. */
    val onLeave: (address: String) -> Unit,
)

/** Starts at once. Removing it from the screen stops the video. */
@Composable
expect fun VideoPlayer(
    video: YouTubeVideo,
    fromSeconds: Int,
    events: VideoEvents,
    modifier: Modifier,
)

/** Survives turning the screen and pausing the session. */
class StepVideoState(
    val video: YouTubeVideo,
    isOpen: Boolean = false,
    seconds: Int = 0,
    val place: WindowPlace = WindowPlace(),
) {
    var isOpen by mutableStateOf(isOpen)
        private set
    var hasFailed by mutableStateOf(false)
        private set

    /** Where to continue. */
    var seconds by mutableIntStateOf(seconds)
        internal set

    fun open() {
        hasFailed = false
        isOpen = true
    }

    fun close() {
        isOpen = false
    }

    fun end() {
        isOpen = false
        seconds = 0
    }

    fun fail() {
        isOpen = false
        hasFailed = true
    }

    companion object {
        internal fun saver(video: YouTubeVideo) = listSaver<StepVideoState, Any>(
            save = { listOf(it.isOpen, it.seconds, it.place.left, it.place.top, it.place.width) },
            restore = {
                StepVideoState(
                    video = video,
                    isOpen = it[0] as Boolean,
                    seconds = it[1] as Int,
                    place = WindowPlace(it[2] as Float, it[3] as Float, it[4] as Float),
                )
            },
        )
    }
}

@Composable
fun rememberStepVideoState(
    video: YouTubeVideo?,
): StepVideoState? {
    if (video == null) return null
    return rememberSaveable(video.id, saver = StepVideoState.saver(video)) { StepVideoState(video) }
}

/**
 * Offers a video. Nothing is loaded from YouTube before the user asks for it,
 * because YouTube then learns about them.
 */
@Composable
fun WatchButton(
    state: StepVideoState,
) {
    val uriHandler = LocalUriHandler.current
    if (state.isOpen) return

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(
            onClick = { if (playsVideosInApp) state.open() else uriHandler.openOrIgnore(state.video.address) },
        ) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
            Text(stringResource(Res.string.video_watch))
        }
        if (state.hasFailed) FormMessage(Res.string.error_offline)
        Text(
            text = stringResource(Res.string.video_from_youtube),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The video between the texts of a step. */
@Composable
fun StepVideo(
    state: StepVideoState,
) {
    WatchButton(state)
    if (!state.isOpen) return

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Player(state, Modifier.fillMaxWidth().aspectRatio(WindowPlace.RATIO).clip(MaterialTheme.shapes.medium))
        TextButton(onClick = state::close) { Text(stringResource(Res.string.video_hide)) }
    }
}

/** The video in front of a drawing. */
@Composable
fun FloatingVideo(
    state: StepVideoState,
) {
    if (state.isOpen) FloatingWindow(state.place, onClose = state::close) { Player(state, it) }
}

@Composable
private fun Player(
    state: StepVideoState,
    modifier: Modifier,
) {
    val uriHandler = LocalUriHandler.current
    var address by remember { mutableStateOf<String?>(null) }

    VideoPlayer(
        video = state.video,
        fromSeconds = state.seconds,
        events = remember(state) {
            VideoEvents(
                onProgress = { state.seconds = it },
                onEnded = state::end,
                onFailed = state::fail,
                onLeave = { address = it },
            )
        },
        modifier = modifier,
    )
    // YouTube does not allow apps to switch off its links.
    address?.let { target ->
        Question(
            title = stringResource(Res.string.video_leave),
            text = Res.string.video_leave_text,
            confirm = Res.string.video_leave_confirm,
            dismiss = Res.string.video_stay,
            onConfirm = { uriHandler.openOrIgnore(target) },
            onClose = { address = null },
        )
    }
}

private fun UriHandler.openOrIgnore(
    address: String,
) = try {
    openUri(address)
} catch (_: IllegalArgumentException) {
    // Nothing on this device opens websites.
}
