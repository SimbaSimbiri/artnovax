package com.simbiri.artnovax.reports

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.runUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ReportTest {
    private val server = FakeServer()

    @Test
    fun `someone upset by a session reports it and is offered help`() = runApp("REGULAR") {
        openReport()
        press("Send report")
        waitForText("Please choose what is wrong.")
        assertEquals("", server.lastReport)

        press("It upset me or did not feel safe")
        onNode(hasText("What happened?") and hasSetTextAction()).performScrollTo().performTextInput(" Too much at once. ")
        press("Send report")
        waitForText("Thank you. We will look into it.")
        waitForText("We are sorry that this session was hard for you.")
        assertEquals("""{"reason":"UPSETTING","details":"Too much at once."}""", server.lastReport)

        press("Get help now")
        waitForText("999")
    }

    @Test
    fun `a second report about the same session is explained`() = runApp("REGULAR") {
        server.lastReport = "sent before"
        openReport()
        press("Something does not work")
        press("Send report")
        waitForText("You already reported this session. We are looking into it.")
    }

    @Test
    fun `an administrator closes a report`() = runApp("ADMIN_EXEC") {
        addReport()
        openInbox()
        waitForText("It does not respect a culture")
        waitForText("The names are wrong.")
        waitForText("30 Dec 2026")

        press("Mark as fixed")
        waitForText("Close this report?")
        press("Close report")
        waitForText("There is nothing here.")
        assertEquals(listOf("""{"status":"RESOLVED"}"""), server.decisions.toList())
    }

    @Test
    fun `authors read reports but cannot close them`() = runApp("PSYCHOLOGIST") {
        addReport()
        openInbox()
        waitForText("The names are wrong.")
        assertTrue(onAllNodes(hasText("Mark as fixed")).fetchSemanticsNodes().isEmpty())
        press("Fixed")
        waitForText("There is nothing here.")
    }

    private fun addReport() {
        server.reports["r1"] = """{"id":"r1","therapySessionId":"1","sessionTitle":"Quiet lines",
            "reason":"CULTURALLY_INSENSITIVE","details":"The names are wrong.","status":"OPEN",
            "createdAt":"2026-12-30T12:00:00Z","closedAt":null}"""
    }

    private fun ComposeUiTest.openReport() {
        press("Sessions")
        press("Grounding Through Color")
        waitForText("Breathe")
        press("Report a problem")
        waitForText("Something else")
    }

    private fun ComposeUiTest.openInbox() {
        press("Me")
        press("Create sessions")
        press("Reports from users")
    }

    private fun ComposeUiTest.press(label: String) {
        val exact = hasTextExactly(label) and hasClickAction()
        val button = if (label == "Grounding Through Color") hasText(label) and hasClickAction() else exact
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val node = onAllNodes(button).let { it[it.fetchSemanticsNodes().lastIndex] }
        try {
            node.performScrollTo()
        } catch (_: AssertionError) {
            // Not everything is part of a list.
        }
        node.performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) = waitUntil(timeoutMillis = 20_000) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun runApp(userType: String, test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_200f)) {
        server.userType = userType
        val services = server.services(MemorySessionStore(FakeServer.session()))
        setContent { App(services) }
        test()
    }
}
