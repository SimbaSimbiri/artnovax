package com.simbiri.artnovax.privacy

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PrivacyTest {
    private val server = FakeServer()
    private val store = MemorySessionStore(FakeServer.session())
    private val folder: File = createTempDirectory("artnovax").toFile()

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `personal suggestions are off until the user allows them`() = runApp {
        openPrivacy()
        choice("Use my past sessions and moods").assertIsOff().performClick()
        waitUntil(timeoutMillis = 20_000) { server.isPersonalized }
        choice("Use my past sessions and moods").assertIsOn().performClick()
        waitUntil(timeoutMillis = 20_000) { !server.isPersonalized }
    }

    @Test
    fun `quick choices are all saved, and unknown ones are kept`() = runApp {
        openPrivacy()
        choice("Touches on trauma").performClick()
        choice("Includes loud sounds").performClick()
        choice("Includes flashing images").performClick()
        choice("Includes loud sounds").performClick()

        waitUntil(timeoutMillis = 20_000) {
            "TRAUMA_RELATED_CONTENT" in server.avoided && "FLASHING_VISUALS" in server.avoided && "LOUD_AUDIO" !in server.avoided
        }
        assertTrue("OTHER" in server.avoided)
    }

    @Test
    fun `a choice that cannot be saved is taken back`() = runApp {
        openPrivacy()
        server.isOffline = true
        choice("Touches on trauma").performClick()
        waitForText("We could not save your last change. Please try again.")
        choice("Touches on trauma").assertIsOff()
    }

    @Test
    fun `the download is readable`() = runBlocking {
        val export = signedInServices().privacy.export()
        val text = assertIs<ApiResult.Success<String>>(export).data
        assertTrue("\"firstName\": \"Ada\"" in text && text.lines().size > 3)
    }

    @Test
    fun `deleting the account needs the password and leaves nothing behind`() {
        runBlocking {
            val services = signedInServices()
            val session = SessionDetails("s", "Color Walk", "Walk.", intensity = "GENTLE", estimatedDurationMinutes = 1)
            services.runs.save(services.runs.newRun(session)!!.copy(stage = RunStage.STEPS))
            withTimeout(20_000) { while (userFolder().list().isNullOrEmpty()) delay(10) }
        }
        runApp {
            openPrivacy()
            press("Delete my account")
            press("Delete forever")
            waitForText("Please fill this in.")

            onNode(hasText("Password") and hasSetTextAction()).performTextInput("wrong")
            press("Delete forever")
            waitForText("The password is not correct. After several wrong tries, wait a few minutes.")
            assertFalse(userFolder().list().isNullOrEmpty())

            onNode(hasText("Password") and hasSetTextAction()).performTextReplacement(FakeServer.PASSWORD)
            press("Delete forever")
            waitForText("Your account has been deleted. Take good care of yourself.")
        }
        assertFalse(userFolder().exists())
        assertNull(runBlocking { store.load() })
    }

    @Test
    fun `communities with other members block the deletion`() {
        server.deletionPlan = """{"canDelete":false,"blockingCommunities":[{"id":"c","name":"Quiet Hands","otherMemberCount":3}]}"""
        runApp {
            openPrivacy()
            press("Delete my account")
            waitForText("• Quiet Hands")
            assertEquals(0, onAllNodes(hasText("Delete forever")).fetchSemanticsNodes().size)
        }
    }

    private fun userFolder() = folder.resolve("runs/user-1")

    private suspend fun signedInServices() = server.services(store, folder.path).also {
        withTimeout(20_000) {
            while (it.accounts.state.value !is com.simbiri.artnovax.account.AccountState.SignedIn) delay(5)
            it.runs.unfinishedRun("none")
        }
    }

    private fun ComposeUiTest.openPrivacy() {
        press("Me")
        press("Privacy and data")
        waitForText("Topics to avoid")
    }

    private fun ComposeUiTest.choice(label: String) = onNode(hasText(label) and isToggleable()).performScrollTo()

    /** The last match, because titles come before buttons. */
    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).run { try { performScrollTo() } catch (_: AssertionError) { this } }.performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_000f)) {
        val services = server.services(store, folder.path)
        setContent { App(services) }
        test()
    }
}
