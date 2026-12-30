package com.simbiri.artnovax.help

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.App
import com.simbiri.artnovax.AppServices
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.account.Session
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class HelpTest {
    private val server = FakeServer()
    private val folder: File = createTempDirectory("artnovax").toFile()
    private val opened = mutableListOf<String>()
    private var canCall = true

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `help is there offline and without an account`() {
        server.isOffline = true
        runApp(session = null) {
            press("Get help now")
            waitForText("Befrienders Kenya")
            waitForText("Monday to Friday, 9:00 to 17:00")
            waitForText("ArtNovaX is not medical or psychological treatment. Please talk to a doctor or another health professional for advice, a diagnosis, or treatment.")
            press("Call 999")
            press("Call +254 722 178 177")
            assertEquals(listOf("tel:999", "tel:+254722178177"), opened)

            onNode(hasContentDescription("Back")).performClick()
            waitForText("Create account")
        }
    }

    @Test
    fun `a device that cannot call says so`() = runApp {
        canCall = false
        press("Get help now")
        press("Call 999")
        waitForText("This device cannot open that. Please use a phone and dial the number yourself.")
    }

    @Test
    fun `newer numbers replace the built-in ones and stay for later`() {
        server.helpLines = """[{"name":"New line","description":"Listens.","phone":"1190","textNumber":null,
            "website":"javascript:alert(1)","availability":"Always","somethingNew":1}]"""
        runApp {
            press("Get help now")
            waitForText("New line")
            assertEquals(0, onAllNodes(hasText("Open the website")).fetchSemanticsNodes().size)
        }
        server.isOffline = true
        assertEquals("New line", runBlocking { server.services(folder = folder.path).helpLines.saved().single().name })
    }

    @Test
    fun `an empty or broken list never hides the numbers`() = runBlocking {
        folder.resolve("help-lines.json").writeText("[{")
        val lines = server.services(folder = folder.path).helpLines
        assertEquals(null, lines.load())
        assertEquals(HelpLineRepository.BUILT_IN, lines.saved())
    }

    @Test
    fun `losing the session does not take the help lines away`() = runApp {
        press("Get help now")
        waitForText("Befrienders Kenya")
        runBlocking { services.accounts.logOut() }
        waitForIdle()
        waitForText("Befrienders Kenya")
        onNode(hasContentDescription("Back")).performClick()
        waitForText("Create account")
    }

    private lateinit var services: AppServices

    private fun ComposeUiTest.press(label: String) {
        val button = hasText(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(
        session: Session? = FakeServer.session(),
        test: ComposeUiTest.() -> Unit,
    ) = runUiTest(Size(500f, 1_100f)) {
        services = server.services(MemorySessionStore(session), folder.path)
        val handler = object : UriHandler {
            override fun openUri(uri: String) {
                require(canCall)
                opened += uri
            }
        }
        setContent { CompositionLocalProvider(LocalUriHandler provides handler) { App(services) } }
        test()
    }
}
