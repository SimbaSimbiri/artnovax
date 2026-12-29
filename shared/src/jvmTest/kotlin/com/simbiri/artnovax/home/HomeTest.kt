package com.simbiri.artnovax.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HomeTest {
    private val server = FakeServer()
    private val folder: File = createTempDirectory("artnovax").toFile()

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `suggestions explain themselves and open the session`() = runApp {
        waitForText(", Ada")
        // The reason that this version does not know is left out.
        waitForExactText("Can support grounding")
        onNodeWithText("Grounding Through Color").performClick()
        waitForText("Can support")
        waitForText("Steps")
    }

    @Test
    fun `a started session can be continued from home`() = runApp {
        waitForText("Grounding Through Color")
        onNodeWithText("Continue where you stopped").assertDoesNotExist()
        onNodeWithText("Grounding Through Color").performClick()
        press("Start"); press("Begin"); press("Next")
        waitForText("2 of 2")
        onNodeWithContentDescription("Close. You can continue later.").performClick()
        onNodeWithContentDescription("Back").performClick()

        waitForText("Step 2 of 2: Color your breath")
        // It is not suggested as well while it can be continued.
        onNodeWithText("Can support grounding").assertDoesNotExist()
        onNodeWithText("Suggested for you").assertDoesNotExist()
        press("Continue")
        waitForText("2 of 2")
        press("Next"); press("Finish"); press("Done")
        waitForText("Suggested for you")
        onNodeWithText("Continue where you stopped").assertDoesNotExist()
    }

    @Test
    fun `offline the saved sessions are shown without reasons`() {
        runBlocking { server.services(folder = folder.path).catalog.loadSessions() }
        server.isOffline = true
        runApp {
            waitForText("Grounding Through Color")
            waitForText("You are offline. This is what we saved last time.")
            onNodeWithText("Can support grounding").assertDoesNotExist()
        }
    }

    @Test
    fun `someone who may need support is met with kindness`() {
        server.supportSuggested = true
        server.reasons = """[{"code":"GENTLE_FOR_NOW","goal":null}]"""
        runApp {
            waitForText("Be gentle with yourself today.")
            waitForText("Gentle, for how you feel now")
        }
    }

    @Test
    fun `all sessions are one touch away`() = runApp {
        press("See all sessions")
        waitForText("Stress relief")
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText("Suggested for you")).fetchSemanticsNodes().isEmpty() }
    }

    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) = waitUntil(timeoutMillis = 20_000) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.waitForExactText(text: String) = waitUntil(timeoutMillis = 20_000) {
        onAllNodes(hasTextExactly(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_200f)) {
        val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        setContent { App(services) }
        test()
    }
}
