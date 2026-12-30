package com.simbiri.artnovax.account

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.simbiri.artnovax.App
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AccountScreensTest {
    private val server = FakeServer()
    private val store = MemorySessionStore()

    @Test
    fun `a new user signs up, confirms the email, and gets in`() = runApp {
        server.isEmailVerified = false
        press("Create account")
        fillSignUp()
        press("Create account")

        waitForText("Confirm your email")
        type("8-digit code", "11111111")
        press("Confirm")
        waitForText("The code is wrong or has expired.")

        clear("8-digit code")
        type("8-digit code", "1234 5678")
        press("Confirm")

        waitForText("Sessions")
        onNode(hasText("Me") and hasClickAction()).performClick()
        waitForText("@quietpainter")
        assertEquals(1, server.requests.count { it == "/auth/register" })
    }

    @Test
    fun `only people aged 18 to 30 can sign up`() = runApp {
        press("Create account")
        fillSignUp()

        listOf(1, 40).forEach { age ->
            clear("Birth date")
            type("Birth date", "01/01/${LocalDate.now().year - age}")
            press("Create account")
            waitForText("ArtNovaX is for people aged 18 to 30.")
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `invited staff may be older than 30`() = runApp {
        press("Create account")
        fillSignUp()
        clear("Birth date")
        type("Birth date", "01/01/${LocalDate.now().year - 50}")
        press("I have an invitation code")
        press("Create account")
        waitForText("Please enter all 8 digits.")
        assertTrue(server.requests.isEmpty())

        type("8-digit code", "11111111")
        press("Create account")
        waitForText("This invitation does not work. Check the code and the email address, or ask for a new invitation.")

        clear("8-digit code")
        type("8-digit code", "12345678")
        press("Create account")
        waitForText("Sessions")
        assertTrue("\"invitationCode\":\"12345678\"" in server.registration)
    }

    @Test
    fun `without an invitation none is sent`() = runApp {
        press("Create account")
        fillSignUp()
        press("I have an invitation code")
        type("8-digit code", "12345678")
        press("I have no invitation code")
        press("Create account")
        waitForText("Sessions")
        assertFalse("invitationCode" in server.registration)
    }

    @Test
    fun `mistakes are explained before anything is sent`() = runApp {
        press("Create account")
        press("Create account")

        waitForText("Please enter a complete email address.")
        onNodeWithText("Please enter a real date, such as 31/12/2001.").performScrollTo().assertIsDisplayed()
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `an email that is taken is explained`() = runApp {
        server.emailTaken = true
        press("Create account")
        fillSignUp()
        press("Create account")
        waitForText("This email already has an account. Log in or reset your password.")
    }

    @Test
    fun `logging in and out`() = runApp {
        press("Log in")
        type("Email", "ada@example.org")
        type("Password", "wrong")
        press("Log in")
        waitForText("Email or password is not correct. After several wrong tries, wait a few minutes.")

        clear("Password")
        type("Password", FakeServer.PASSWORD)
        press("Log in")
        waitForText("Sessions")

        onNode(hasText("Me") and hasClickAction()).performClick()
        press("Log out")
        waitForText("A calmer way to create.")
        waitForText("Create account")
        assertNull(runBlocking { store.load() })
    }

    @Test
    fun `a lost password is replaced and the user gets in`() = runApp {
        press("Log in")
        type("Email", "ada@example.org")
        press("Forgot your password?")
        press("Send code")
        waitForText("8-digit code")
        type("8-digit code", "12345678")
        type("New password", FakeServer.PASSWORD)
        press("Set new password")
        waitForText("Sessions")
    }

    @Test
    fun `changing the password and logging out everywhere`() {
        runBlocking { store.save(FakeServer.session()) }
        runApp {
            press("Me")
            press("Password and devices")
            type("Current password", "not the right one")
            type("New password", "another quiet morning")
            pressChange()
            waitForText("The current password is not correct. After several wrong tries, wait a few minutes.")

            clear("Current password")
            type("Current password", FakeServer.PASSWORD)
            clear("New password")
            type("New password", FakeServer.PASSWORD)
            pressChange()
            waitForText("Please choose a password that differs from the current one.")

            clear("New password")
            type("New password", "another quiet morning")
            pressChange()
            waitForText("Your password is changed.")
            assertEquals("another quiet morning", server.password)

            press("Log out on all devices")
            waitForText("Log out everywhere?")
            press("Log out")
            waitForText("A calmer way to create.")
            assertTrue("/me/sessions" in server.requests)
            assertNull(runBlocking { store.load() })
        }
    }

    @Test
    fun `being offline is explained`() = runApp {
        server.isOffline = true
        press("Log in")
        type("Email", "ada@example.org")
        type("Password", FakeServer.PASSWORD)
        press("Log in")
        waitForText("We could not reach ArtNovaX. Check your internet connection and try again.")
    }

    @Test
    fun `an ended session leads back to the start`() {
        runBlocking { store.save(FakeServer.session(number = 50)) }
        runApp { waitForText("Please log in again to continue.") }
    }

    /** The title has the same text but is no button. */
    private fun ComposeUiTest.pressChange() =
        onNode(hasText("Change password") and hasClickAction()).performScrollTo().performClick()

    private fun ComposeUiTest.fillSignUp() {
        type("Email", "ada@example.org")
        type("New password", FakeServer.PASSWORD)
        type("First name", "Ada")
        type("Last name", "Test")
        type("Account name", "quietpainter")
        type("Birth date", "31/12/${LocalDate.now().year - 25}")
    }

    private fun ComposeUiTest.type(label: String, text: String) {
        waitForText(label)
        onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(text)
    }

    private fun ComposeUiTest.clear(label: String) =
        onNode(hasText(label) and hasSetTextAction()).performTextReplacement("")

    /** The last match, because titles come before buttons. */
    private fun ComposeUiTest.press(label: String) {
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        val buttons = onAllNodes(hasText(label) and hasClickAction() and !hasSetTextAction())
        buttons[buttons.fetchSemanticsNodes().lastIndex].performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(500f, 1_200f)) {
        val services = server.services(store)
        setContent { App(services) }
        test()
    }
}
