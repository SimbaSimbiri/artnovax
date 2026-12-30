package com.simbiri.artnovax.video

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

actual val playsVideosInApp: Boolean = true

/** The player of YouTube without its cookies. It needs JavaScript. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun VideoPlayer(
    video: YouTubeVideo,
    fromSeconds: Int,
    events: VideoEvents,
    modifier: Modifier,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    // Otherwise the sound goes on after leaving the app.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { webView?.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { webView?.onResume() }

    // Asking is safer than letting a website call into the app.
    LaunchedEffect(webView, events) {
        val view = webView ?: return@LaunchedEffect
        while (true) {
            delay(ASK_EVERY_MILLIS)
            view.evaluateJavascript(STATE_AND_TIME) { answer -> report(answer, events) }
        }
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                // The user has already pressed play in the app.
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(Color.BLACK)
                webViewClient = PlayerClient(events)
                // YouTube only plays when it is told which app asks.
                val origin = "https://${context.packageName}"
                loadDataWithBaseURL(origin, pageOf(video, fromSeconds, origin), "text/html", "utf-8", null)
                webView = this
            }
        },
        modifier = modifier,
        onRelease = {
            webView = null
            it.destroy()
        },
    )
}

/** Keeps the small player from turning into a browser. */
private class PlayerClient(
    private val events: VideoEvents,
) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (!request.isForMainFrame) return false
        if (request.url.scheme == "https") events.onLeave(request.url.toString())
        return true
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.url.toString() == PLAYER_SCRIPT) events.onFailed()
    }
}

/** The [answer] is empty while the player loads, and otherwise like "1,42". */
private fun report(
    answer: String?,
    events: VideoEvents,
) {
    val (state, seconds) = answer?.trim('"')?.split(",")?.mapNotNull { it.toIntOrNull() }
        ?.takeIf { it.size == 2 } ?: return

    when (state) {
        ENDED -> events.onEnded()
        PLAYING, PAUSED -> events.onProgress(seconds)
    }
}

private fun pageOf(
    video: YouTubeVideo,
    fromSeconds: Int,
    origin: String,
) = """
    <!DOCTYPE html>
    <html>
    <head>
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="referrer" content="strict-origin-when-cross-origin">
    <style>body { margin: 0; background: #000 } iframe { position: fixed; border: 0; width: 100%; height: 100% }</style>
    </head>
    <body>
    <div id="video"></div>
    <script>
    var player;
    function onYouTubeIframeAPIReady() {
        player = new YT.Player("video", {
            host: "https://www.youtube-nocookie.com",
            videoId: "${video.id}",
            playerVars: { autoplay: 1, playsinline: 1, rel: 0, fs: 0, start: $fromSeconds, origin: "$origin" }
        });
    }
    </script>
    <script src="$PLAYER_SCRIPT"></script>
    </body>
    </html>
""".trimIndent()

private const val PLAYER_SCRIPT = "https://www.youtube.com/iframe_api"
private const val STATE_AND_TIME =
    "window.player && player.getPlayerState ? player.getPlayerState() + ',' + Math.floor(player.getCurrentTime()) : ''"
private const val ASK_EVERY_MILLIS = 500L

/** Numbers that YouTube uses. */
private const val ENDED = 0
private const val PLAYING = 1
private const val PAUSED = 2
