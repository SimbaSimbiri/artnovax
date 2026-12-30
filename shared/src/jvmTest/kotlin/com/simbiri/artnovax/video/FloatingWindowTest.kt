package com.simbiri.artnovax.video

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.simbiri.artnovax.drawing.DrawingBoard
import com.simbiri.artnovax.drawing.DrawingState
import com.simbiri.artnovax.runUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FloatingWindowTest {
    private val drawing by lazy { DrawingState() }
    private val place = WindowPlace()
    private var isClosed = false

    @Test
    fun `the video gets larger and smaller, but never too small for YouTube`() = show {
        val before = video().width
        onNodeWithText("Larger").performClick()
        waitForIdle()
        assertTrue(video().width > before)

        repeat(10) { onNodeWithText("Smaller").performClick() }
        waitForIdle()
        assertTrue(video().height.value >= 199.5f)
    }

    @Test
    fun `the corner changes the size and the bar moves the video`() = show {
        val first = video()
        onNodeWithContentDescription("Drag to change the size of the video").performTouchInput {
            swipe(center, center + Offset(-80f, 0f))
        }
        waitForIdle()
        val smaller = video()
        assertTrue(smaller.width < first.width)
        assertEquals(first.left, smaller.left)

        onNodeWithContentDescription("Drag to change the size of the video").performTouchInput {
            swipe(center + Offset(-60f, 0f), center + Offset(-160f, 150f))
        }
        waitForIdle()
        assertTrue(video().top > smaller.top && video().left < smaller.left)
        assertEquals(smaller.width, video().width)
    }

    @Test
    fun `drawing works beside the video and not through it`() = show {
        onNodeWithTag("video").performTouchInput { swipe(center, center + Offset(60f, 20f)) }
        waitForIdle()
        assertTrue(drawing.isEmpty)

        onNodeWithContentDescription("Drawing area").performTouchInput {
            swipe(Offset(40f, height - 40f), Offset(200f, height - 80f))
        }
        waitForIdle()
        assertFalse(drawing.isEmpty)
    }

    @Test
    fun `closing asks nothing`() = show {
        onNodeWithContentDescription("Close the video").performClick()
        assertTrue(isClosed)
    }

    @Test
    fun `it stays inside after turning the screen`() {
        val moved = WindowPlace(left = 700f, top = 900f, width = 800f)

        listOf(380f to 520f, 1_000f to 600f, 480f to 330f, 100f to 60f).forEach { (width, height) ->
            val visible = moved.placeIn(width, height)
            assertTrue(visible.left >= 0f && visible.left + visible.width <= width + 0.01f)
            assertTrue(visible.top >= 0f)
            assertTrue(visible.top + visible.width / WindowPlace.RATIO + WindowPlace.BAR_HEIGHT <= height + 0.01f)
        }
    }

    private fun ComposeUiTest.video() = onNodeWithTag("video").getUnclippedBoundsInRoot()

    private fun show(test: ComposeUiTest.() -> Unit) = runUiTest(Size(1_000f, 1_400f)) {
        setContent {
            DrawingBoard(
                state = drawing,
                overlay = {
                    FloatingWindow(place, onClose = { isClosed = true }) { Box(it.testTag("video")) }
                },
            )
        }
        test()
    }
}
