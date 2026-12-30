package com.simbiri.artnovax.video

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.runUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class VideoTest {

    @Test
    fun `usual links lead to the video`() {
        listOf(
            "https://www.youtube.com/watch?v=pY0Ldqwmz_Q",
            "https://youtube.com/watch?list=abc&v=pY0Ldqwmz_Q&t=10s",
            "https://m.youtube.com/watch?v=pY0Ldqwmz_Q",
            " https://youtu.be/pY0Ldqwmz_Q?si=share ",
            "https://www.youtube.com/shorts/pY0Ldqwmz_Q",
        ).forEach { assertEquals("pY0Ldqwmz_Q", YouTubeVideo.of(it)?.id, it) }
    }

    @Test
    fun `other links are refused`() {
        listOf(
            "http://www.youtube.com/watch?v=pY0Ldqwmz_Q",
            "https://www.youtube.com.evil.com/watch?v=pY0Ldqwmz_Q",
            "https://evil.com/?u=https://youtu.be/pY0Ldqwmz_Q",
            "https://www.youtube.com/watch?v=pY0Ldqwmz_Q\"onload=",
            "https://www.youtube.com/@channel",
            "",
        ).forEach { assertNull(YouTubeVideo.of(it), it) }
    }

    @Test
    fun `nothing opens before the user asks for it`() = runUiTest(Size(600f, 600f)) {
        val opened = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                StepVideo(StepVideoState(checkNotNull(YouTubeVideo.of("https://youtu.be/pY0Ldqwmz_Q"))))
            }
        }
        waitForIdle()
        assertEquals(emptyList(), opened)
        onNodeWithText("Watch the video").performClick()
        assertEquals(listOf("https://www.youtube.com/watch?v=pY0Ldqwmz_Q"), opened)
    }
}
