package com.simbiri.artnovax.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.drawingtest.FrameStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class DrawingTestScreenTest {

    @Test
    fun `drawing works with touch and mouse and can be undone`() = runSkikoComposeUiTest(size = Size(1_100f, 760f)) {
        openApp()
        onNode(hasText("Sessions") and hasClickAction()).performClick()
        onNodeWithText("Drawing test").performClick()
        onNodeWithText("Undo").assertIsNotEnabled()

        onNodeWithContentDescription("Drawing area").performTouchInput {
            down(Offset(50f, 50f)); moveTo(Offset(200f, 120f)); up()
        }
        onNodeWithText("Undo").assertIsEnabled().performClick()
        onNodeWithText("Undo").assertIsNotEnabled()

        onNodeWithContentDescription("Drawing area").performMouseInput {
            moveTo(Offset(60f, 60f)); press(); moveTo(Offset(180f, 90f)); release(); exit()
        }
        onNodeWithText("Undo").assertIsEnabled()

        onNodeWithText("Clear").performClick()
        onNodeWithText("Fingers draw").performClick()
        onNodeWithContentDescription("Drawing area").performTouchInput { down(center); moveBy(Offset(40f, 0f)); up() }
        onNodeWithText("Undo").assertIsNotEnabled()

        onNodeWithText("Close").performClick()
        onNodeWithText("Drawing test").assertExists()
    }

    @Test
    fun `speed test reports a result`() = runSkikoComposeUiTest(size = Size(1_100f, 760f)) {
        openApp()
        onNode(hasText("Sessions") and hasClickAction()).performClick()
        onNodeWithText("Drawing test").performClick()

        onNodeWithText("Run speed test").performClick()
        waitUntil(timeoutMillis = 30_000) {
            onAllNodes(hasText("95% of frames within", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Run speed test").assertIsEnabled()
    }

    private fun ComposeUiTest.openApp() {
        val services = FakeServer().services(MemorySessionStore(FakeServer.session()))
        setContent { App(services) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Sessions")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `frame statistics describe the intervals`() {
        val times = (0..99).map { it * 16_000_000L } + (99 * 16_000_000L + 50_000_000L)
        val stats = FrameStats.of(times)!!

        assertEquals(100, stats.frames)
        assertEquals(16.0, stats.medianMillis)
        assertEquals(16.0, stats.p95Millis)
        assertEquals(50.0, stats.longestMillis)
        assertNull(FrameStats.of(listOf(1L)))
    }
}
