package com.simbiri.artnovax.video

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

actual val playsVideosInApp: Boolean = true

/** The player of YouTube without its cookies. It needs JavaScript. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun VideoPlayer(
    video: YouTubeVideo,
    modifier: Modifier,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    // Otherwise the sound goes on after leaving the app.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { webView?.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { webView?.onResume() }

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
                webViewClient = LinksOpenOutside
                // YouTube only plays when it is told which app asks.
                loadDataWithBaseURL("https://${context.packageName}", pageOf(video), "text/html", "utf-8", null)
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
private object LinksOpenOutside : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (!request.isForMainFrame) return false
        if (request.url.scheme == "https") {
            try {
                view.context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
            } catch (_: ActivityNotFoundException) {
                // Nothing on this device opens websites.
            }
        }
        return true
    }
}

private fun pageOf(
    video: YouTubeVideo,
) = """
    <!DOCTYPE html>
    <html>
    <head><meta name="viewport" content="width=device-width, initial-scale=1"></head>
    <body style="margin:0;background:#000">
    <iframe src="https://www.youtube-nocookie.com/embed/${video.id}?autoplay=1&playsinline=1&rel=0&fs=0"
        style="border:0;position:fixed;width:100%;height:100%" allow="autoplay; encrypted-media"
        referrerpolicy="strict-origin-when-cross-origin"></iframe>
    </body>
    </html>
""".trimIndent()
