package com.simbiri.artnovax.team

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class TeamTest {
    private val server = FakeServer()

    @Test
    fun `an administrator invites a psychologist and withdraws it`() = runApp("ADMIN_EXEC") {
        press("Invite staff")
        waitForText("Nobody is invited at the moment.")

        press("Send invitation")
        waitForText("Please enter a complete email address.")
        type("ada@example.org")
        press("Send invitation")
        waitForText("This email already has an account, so it cannot be invited.")

        type("new@example.org")
        press("Send invitation")
        waitForText("The invitation to new@example.org is on its way.")
        waitForText("Psychologist · works for 7 more days")
        assertEquals(mapOf("new@example.org" to 3), server.invitations.toMap())

        press("Withdraw")
        waitForText("Withdraw this invitation?")
        press("Withdraw")
        waitForText("Nobody is invited at the moment.")
        assertTrue(server.invitations.isEmpty())
    }

    @Test
    fun `inviting an administrator comes with a note`() = runApp("DEV") {
        press("Invite staff")
        waitForText("Nobody is invited at the moment.")
        type("new@example.org")
        press("Administrator")
        waitForText("This person will be able to invite others and change what they may do.")
        press("Send invitation")
        waitForText("Administrator · works for 7 more days")
        assertEquals(4, server.invitations["new@example.org"])
    }

    @Test
    fun `others cannot invite`() = runApp("PSYCHOLOGIST") {
        waitForText("Create sessions")
        assertEquals(0, onAllNodesWithText("Invite staff").fetchSemanticsNodes().size)
    }

    @Test
    fun `the last day counts`() {
        val invitation = Invitation("1", "new@example.org", "PSYCHOLOGIST", Instant.parse("2027-01-06T12:00:00Z"))

        assertEquals(1, invitation.daysLeft(Instant.parse("2027-01-06T11:00:00Z")))
        assertEquals(2, invitation.daysLeft(Instant.parse("2027-01-05T11:00:00Z")))
    }

    private fun ComposeUiTest.type(text: String) {
        onNode(hasSetTextAction()).performScrollTo().performTextReplacement(text)
    }

    private fun ComposeUiTest.press(label: String) {
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        val buttons = onAllNodes(hasText(label) and hasClickAction())
        buttons[buttons.fetchSemanticsNodes().lastIndex].performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(userType: String, test: ComposeUiTest.() -> Unit) = runUiTest(Size(500f, 1_200f)) {
        server.userType = userType
        val store = MemorySessionStore()
        runBlocking { store.save(FakeServer.session()) }
        val services = server.services(store)
        setContent { App(services) }
        press("Me")
        test()
    }
}
