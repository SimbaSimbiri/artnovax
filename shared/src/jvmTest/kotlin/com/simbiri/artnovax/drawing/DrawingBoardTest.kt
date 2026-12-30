package com.simbiri.artnovax.drawing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.runUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DrawingBoardTest {

    /** Created later, because Compose has to prepare its graphics first. */
    private val state by lazy { DrawingState() }

    @Test
    fun `finger and mouse draw and can be undone`() = runUiTest(Size(700f, 700f)) {
        setContent { DrawingBoard(state, Modifier.fillMaxSize()) }
        onNodeWithText("Undo").assertIsNotEnabled()

        onNodeWithContentDescription("Drawing area").performTouchInput {
            down(Offset(50f, 50f)); moveTo(Offset(200f, 120f)); up()
        }
        onNodeWithContentDescription("Drawing area").performMouseInput {
            moveTo(Offset(60f, 60f)); press(); moveTo(Offset(180f, 90f)); release(); exit()
        }
        assertEquals(2, state.strokes.size)
        onNodeWithText("Undo").assertIsEnabled().performClick()
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `opacity and layers are chosen in menus`() = runUiTest(Size(1_000f, 700f)) {
        setContent { DrawingBoard(state, Modifier.fillMaxSize()) }
        onNodeWithText("Opacity: 100%").performScrollTo().performClick()
        onNodeWithText("50%").performClick()
        onNodeWithText("Opacity: 50%").assertExists()
        assertEquals(0.5f, state.opacity)

        onNodeWithText("Layer 1").performScrollTo().performClick()
        onNodeWithText("Layer 2").performClick()
        assertEquals(1, state.layer)

        onNodeWithText("Layer 2").performClick()
        // From the highest to the lowest.
        onAllNodesWithText("Hide")[2].performClick()
        assertEquals(setOf(0), state.hiddenLayers)
        onNodeWithText("Show").performClick()
        assertEquals(emptySet(), state.hiddenLayers)
    }

    @Test
    fun `two fingers zoom instead of drawing`() = runUiTest(Size(700f, 700f)) {
        setContent { DrawingBoard(state, Modifier.fillMaxSize()) }
        onNodeWithText("Show all").assertDoesNotExist()

        onNodeWithContentDescription("Drawing area").performTouchInput {
            down(0, Offset(300f, 300f)); down(1, Offset(340f, 300f))
            repeat(10) { step ->
                updatePointerTo(0, Offset(300f - step * 10, 300f)); updatePointerTo(1, Offset(340f + step * 10, 300f)); move()
            }
            up(1)
            // The finger that is left must not draw.
            moveTo(0, Offset(100f, 100f)); up(0)
        }
        assertTrue(state.isZoomed)
        assertTrue(state.isEmpty)

        onNodeWithText("Show all").performClick()
        assertFalse(state.isZoomed)
    }

    @Test
    fun `the mouse wheel zooms`() = runUiTest(Size(700f, 700f)) {
        setContent { DrawingBoard(state, Modifier.fillMaxSize()) }
        onNodeWithContentDescription("Drawing area").performMouseInput {
            moveTo(Offset(200f, 200f)); scroll(-3f, ScrollWheel.Vertical)
        }
        waitForIdle()
        assertTrue(state.isZoomed)
    }

    @Test
    fun `turning the screen keeps the page`() = runUiTest(Size(900f, 900f)) {
        var isTurned by mutableStateOf(false)
        setContent {
            Box(if (isTurned) Modifier.size(400.dp, 800.dp) else Modifier.size(800.dp, 400.dp)) {
                DrawingBoard(state, Modifier.fillMaxSize())
            }
        }
        onNodeWithContentDescription("Drawing area").performTouchInput {
            down(Offset(20f, 50f)); moveTo(Offset(780f, 60f)); up()
        }
        val page = state.pageSize
        isTurned = true
        waitForIdle()

        assertEquals(page, state.pageSize)
        val right = state.transform.toView(Offset(page.width, 0f)).x
        assertTrue(right <= 400.5f, "right edge at $right")
    }
}
