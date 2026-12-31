package com.simbiri.artnovax.breathing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.runUiTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class BreathingTest {
    @Test
    fun `every phase comes in turn and a new round follows`() {
        val phases = (0L..34_000L step 2_000).map { BreathingGuide.BOX.momentAt(it).phase }
        val round = listOf(BreathPhase.IN, BreathPhase.HOLD, BreathPhase.OUT, BreathPhase.REST).flatMap { listOf(it, it) }
        assertEquals(round + round + listOf(BreathPhase.IN, BreathPhase.IN), phases)

        // Phases without any time never appear.
        assertEquals(setOf(BreathPhase.IN, BreathPhase.OUT), (0L..20_000L step 100).map { BreathingGuide.CALM.momentAt(it).phase }.toSet())
        assertEquals(listOf(4, 4, 1, 6), listOf(0L, 1L, 3_999L, 4_000L).map { BreathingGuide.CALM.momentAt(it).secondsLeft })
    }

    @Test
    fun `the lungs fill and empty without jumps`() {
        listOf(BreathingGuide.CALM, BreathingGuide.EVEN, BreathingGuide.BOX, BreathingGuide.LONG_OUT).forEach { guide ->
            (0L..2 * guide.roundMillis step 20).map { guide.momentAt(it).fullness }.zipWithNext { before, after ->
                assertTrue(kotlin.math.abs(after - before) < 0.05f, "$guide")
            }
        }
    }

    @Test
    fun `unknown shapes and strange times do no harm`() {
        val step = Json.decodeFromString<SessionStep>(
            """{"id":"1","orderIndex":0,"title":"a","instructions":"b","whyThisHelps":"c","modality":"BREATHING",
                "estimatedDurationSeconds":60,"breathing":{"shape":"STAR","inhaleSeconds":0,"holdSeconds":-3,"exhaleSeconds":0}}"""
        )
        val guide = checkNotNull(step.breathing)
        assertEquals(BreathingShape.CIRCLE, guide.look)
        assertEquals(2_000, guide.roundMillis)
        assertFalse(guide.includesHolding)
    }

    @Test
    fun `rhythm and shape are chosen with a preview`() {
        var guide by mutableStateOf(BreathingGuide.CALM)
        show({ BreathingChoices(guide) { guide = it } }) {
            press("Square 4-4-4-4")
            assertEquals(BreathingGuide.BOX, guide)
            onNodeWithText("This includes holding the breath.", substring = true).assertExists()

            press("Flower")
            onNodeWithContentDescription("Breathe out: one second more").performClick()
            mainClock.advanceTimeBy(100)
            repeat(2) { onNodeWithContentDescription("Breathe in: one second less").performClick(); mainClock.advanceTimeBy(100) }
            onNodeWithContentDescription("Breathe in: one second less").assertIsNotEnabled()
            assertEquals(BreathingGuide("FLOWER", 2, 4, 5, 4), guide)
        }
    }

    @Test
    fun `the words follow the rhythm`() = show({ BreathingAnimation(BreathingGuide.BOX) }) {
        listOf("Breathe in", "Hold", "Breathe out", "Hold", "Breathe in").forEach {
            onNodeWithText(it).assertExists()
            mainClock.advanceTimeBy(4_000)
        }
    }

    private fun ComposeUiTest.press(label: String) {
        onNode(hasTextExactly(label) and hasClickAction()).performClick()
        mainClock.advanceTimeBy(100)
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit, test: ComposeUiTest.() -> Unit) =
        runUiTest(Size(600f, 1_400f)) {
            mainClock.autoAdvance = false
            setContent { androidx.compose.foundation.layout.Column { content() } }
            mainClock.advanceTimeBy(100)
            test()
        }
}
