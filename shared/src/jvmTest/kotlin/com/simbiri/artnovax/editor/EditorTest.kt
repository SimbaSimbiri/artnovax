package com.simbiri.artnovax.editor

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.runUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class EditorTest {
    private val server = FakeServer().apply { userType = "PSYCHOLOGIST" }
    private val editor = server.editor

    @Test
    fun `a psychologist writes a session and sends it for review`() = runApp {
        openEditor()
        press("New session")
        press("Save")
        waitForText("Please use at least 3 characters.")
        type("Title", "Quiet lines")
        press("Save")

        waitForText("There are no steps yet.")
        waitForText("• What the session is about")
        onNode(hasTextExactly("Send for review")).assertIsNotEnabled()

        press("Edit details")
        type("What is this session about?", "Slow lines for busy days.")
        press("Focus")
        press("Can bring up strong feelings")
        press("Save")
        repeat(3) { number ->
            press("Add a step")
            waitForText("Instructions")
            type("Title", "Line $number")
            type("Instructions", "Draw a line.")
            type("Why does this help?", "It slows you down.")
            type("Goal of this step", "Attention")
            type("Minutes", "5")
            if (number == 0) type("Link to a YouTube video", "https://youtu.be/pY0Ldqwmz_Q?si=x")
            press("Save")
            waitForText("${number + 1}. Line $number")
        }
        press("Send for review")
        waitForText("This session is waiting for a review. Nobody can review their own work.")

        val saved = editor.sessions.single()
        assertEquals("IN_REVIEW", saved.status)
        assertEquals(listOf("FOCUS"), saved.goalTags)
        assertEquals(listOf("HIGH_EMOTIONAL_INTENSITY"), saved.contraindications)
        assertEquals(listOf(300, 300, 300), saved.steps.map { it.estimatedDurationSeconds })
        assertEquals(listOf("https://www.youtube.com/watch?v=pY0Ldqwmz_Q", null, null), saved.steps.map { it.videoUrl })
        assertFalse(isShown("Edit details"))
    }

    @Test
    fun `saving keeps what the form does not show`() {
        editor.session("Old lines", steps = 3)
        runApp {
            openEditor()
            press("Old lines")
            press("Edit details")
            waitForText("Short line below the title")
            type("Short line below the title", "Breathe")
            press("Save")
            waitForText("Breathe")

            press("Edit", number = 0)
            waitForText("Instructions")
            onNode(hasText("Title") and hasSetTextAction()).performTextReplacement("First part")
            press("Save")
            waitForText("1. First part")
        }
        val saved = editor.sessions.single()
        assertEquals("ART_SKILL", saved.therapeuticPriority)
        assertEquals("en-KE", saved.locale)
        assertEquals(listOf("Kenyan"), saved.cultureTags)
        assertEquals(listOf("A_NEW_CAUTION"), saved.contraindications)
        // Not rounded to two minutes.
        assertEquals(90, saved.steps.first().estimatedDurationSeconds)
    }

    @Test
    fun `a breathing step gets its own rhythm`() {
        editor.session("Quiet lines", steps = 1)
        runApp {
            openEditor()
            press("Quiet lines")
            press("Edit")
            waitForText("Instructions")
            press("Breathing")
            press("Square 4-4-4-4")
            press("Flower")
            press("Save")
            waitForText("• The note “Includes holding your breath”, because a step includes it")
            assertEquals(BreathingGuide("FLOWER", 4, 4, 4, 4), editor.sessions.single().steps.single().breathing)

            press("Edit")
            waitForText("Instructions")
            press("Doodling")
            press("Save")
            waitForText("Doodling · 2 min")
            assertNull(editor.sessions.single().steps.single().breathing)
        }
    }

    @Test
    fun `steps are moved and deleted`() {
        editor.session("Order", steps = 3)
        runApp {
            openEditor()
            press("Order")
            press("Move down", number = 0)
            waitForText("1. Part 2")
            press("Delete", number = 2)
            waitForText("Delete “Part 3”?")
            press("Delete", number = 3)
            waitUntil(timeoutMillis = 20_000) { !isShown("3. Part 3") }
        }
        assertEquals(listOf("Part 2", "Part 1"), editor.sessions.single().steps.map { it.title })
    }

    @Test
    fun `nothing that was typed gets lost by accident`() {
        editor.session("Notes", steps = 1)
        runApp {
            openEditor()
            press("Notes")
            press("Add a step")
            waitForText("Instructions")
            onNode(hasContentDescription("Back")).performClick()
            waitForText("Add a step")
            assertFalse(isShown("Leave without saving?"))

            press("Add a step")
            waitForText("Instructions")
            type("Title", "Long thoughts")
            onNode(hasContentDescription("Back")).performClick()
            waitForText("Leave without saving?")
            press("Cancel")
            waitForText("Long thoughts")
            onNode(hasContentDescription("Back")).performClick()
            press("Leave")
            waitForText("1. Part 1")
        }
        assertEquals(1, editor.sessions.single().steps.size)
    }

    @Test
    fun `a reviewer decides about the work of others, but not about their own`() {
        server.userType = "ADMIN_EXEC"
        editor.session("My own", status = "IN_REVIEW", steps = 3)
        editor.session("From a colleague", author = "user-2", status = "IN_REVIEW", steps = 3)
        runApp {
            openEditor()
            press("My own")
            waitForText("This session is waiting for a review. Nobody can review their own work.")
            assertFalse(isShown("Publish"))
            onNode(hasContentDescription("Back")).performClick()

            press("From a colleague")
            press("Publish")
            waitForText("Publish?")
            press("Publish", number = 1)
            waitForText("Take offline")
        }
        assertEquals(listOf("IN_REVIEW", "PUBLISHED"), editor.sessions.map { it.status })
    }

    @Test
    fun `a published session is changed through a new version`() {
        editor.session("Known", status = "PUBLISHED", steps = 3)
        runApp {
            openEditor()
            press("Known")
            assertFalse(isShown("Edit details"))
            press("Write a new version")
            waitForText("Edit details")
        }
        assertEquals(listOf(1 to "PUBLISHED", 2 to "DRAFT"), editor.sessions.map { it.version to it.status })
    }

    @Test
    fun `others do not see the editor`() {
        server.userType = "ENTHUSIAST"
        runApp {
            openProfile()
            waitForText("Privacy and data")
            waitForIdle()
            assertFalse(isShown("Create sessions"))
        }
    }

    @Test
    fun `the checklist follows the rules of the server`() {
        val good = editor.session("Good", steps = 3)
        fun gaps(change: ManagedSession.() -> ManagedSession) = EditorRules.gapsOf(good.change())
        fun steps(change: ManagedStep.() -> ManagedStep) = gaps { copy(modules = modules.map { it.change() }) }

        assertEquals(emptyList(), gaps { this })
        assertEquals(listOf<Gap>(Gap.NoDescription), gaps { copy(description = " ") })
        assertEquals(listOf<Gap>(Gap.NoGoal), gaps { copy(goalTags = emptyList()) })
        assertEquals(listOf<Gap>(Gap.WrongStepCount), gaps { copy(modules = modules.take(2)) })
        assertEquals(listOf<Gap>(Gap.TooLong), steps { copy(estimatedDurationSeconds = 3_600) })
        assertEquals(3, steps { copy(estimatedDurationSeconds = 5) }.size)
        assertEquals(listOf<Gap>(Gap.NoHoldingCaution), steps { copy(modality = "BREATHING", breathing = BreathingGuide.BOX) })
        assertTrue(steps { copy(modality = "BREATHING", breathing = BreathingGuide.CALM) }.isEmpty())
        assertEquals(3, steps { copy(modality = "GUIDED_VIDEO") }.size)
        assertTrue(steps { copy(modality = "GUIDED_VIDEO", videoUrl = "https://youtu.be/pY0Ldqwmz_Q") }.isEmpty())
        assertNull(Account("a", "b").userType)
    }

    private fun ComposeUiTest.openProfile() {
        waitForText("Sessions")
        onNode(hasText("Me") and hasClickAction()).performClick()
    }

    private fun ComposeUiTest.openEditor() {
        openProfile()
        press("Create sessions")
        waitForText("Sessions that you write here reach users only after someone else has reviewed them.")
    }

    private fun ComposeUiTest.isShown(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.type(label: String, text: String) =
        onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(text)

    /** Cards contain more than their title. Of several buttons, [number] says which. */
    private fun ComposeUiTest.press(label: String, number: Int? = null) {
        val exact = hasTextExactly(label) and hasClickAction()
        val any = hasText(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(any).fetchSemanticsNodes().size > (number ?: 0) }
        val button = if (onAllNodes(exact).fetchSemanticsNodes().size > (number ?: 0)) exact else any
        val node = onAllNodes(button)[number ?: 0]
        try {
            node.performScrollTo()
        } catch (_: AssertionError) {
            // Buttons in dialogs do not scroll.
        }
        node.performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { isShown(text) }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_100f)) {
        val services = server.services(MemorySessionStore(FakeServer.session()))
        setContent { App(services) }
        test()
    }
}
