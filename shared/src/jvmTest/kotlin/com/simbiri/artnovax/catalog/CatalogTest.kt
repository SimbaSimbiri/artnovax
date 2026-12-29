package com.simbiri.artnovax.catalog

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.FakeSession
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.network.isNotFound
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CatalogTest {
    private val server = FakeServer()
    private val folder: File = createTempDirectory("artnovax").toFile()
    private val sleep = FakeSession("2", "Night Sky", listOf("SLEEP_SUPPORT"), listOf("BREATH_HOLDING", "A_NEW_DANGER"))

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `long lists are loaded completely`() = runBlocking {
        server.sessions = List(230) { FakeSession("$it", "Session $it", listOf("FOCUS")) }
        val result = catalog().loadSessions()

        assertEquals(230, assertIs<ApiResult.Success<List<SessionSummary>>>(result).data.size)
        assertEquals(3, server.requests.count { it == "/therapy-sessions" })
    }

    @Test
    fun `sessions seen once can be read offline after a restart`() = runBlocking {
        catalog().run { loadSessions(); loadDetails("1") }
        server.isOffline = true
        val restarted = catalog()

        assertEquals(ApiResult.Failure(ApiError.Offline), restarted.loadDetails("1"))
        assertEquals(listOf("Grounding Through Color"), restarted.savedSessions()?.map { it.title })
        assertEquals(listOf("Breathe", "Color your breath"), restarted.savedDetails("1")?.steps?.map { it.title })
    }

    @Test
    fun `sessions that are withdrawn disappear from the device`() = runBlocking {
        val catalog = catalog()
        catalog.loadSessions()
        catalog.loadDetails("1")
        server.sessions = emptyList()

        assertTrue(catalog.loadDetails("1").isNotFound())
        assertNull(catalog().savedDetails("1"))
        assertEquals(emptyList(), catalog().savedSessions())
    }

    @Test
    fun `a damaged copy is ignored`() = runBlocking {
        File(folder, "catalog.json").writeText("{ broken")
        assertNull(catalog().savedSessions())
        assertIs<ApiResult.Success<*>>(catalog().loadSessions())
        assertEquals(1, catalog().savedSessions()?.size)
    }

    @Test
    fun `sessions can be filtered by goal and opened`() = runApp {
        server.sessions += sleep
        openSessions()
        waitForText("Night Sky")

        // The card of the session says "Sleep" too.
        onNode(hasText("Sleep") and hasClickAction() and !hasText("Night Sky")).performClick()
        onNodeWithText("Grounding Through Color").assertDoesNotExist()
        onNode(hasText("Sleep") and hasClickAction() and !hasText("Night Sky")).performClick()
        onNodeWithText("Grounding Through Color").assertIsDisplayed()

        onNodeWithText("Night Sky").performClick()
        waitForText("Good to know before you start")
        onNodeWithText("Includes holding your breath").assertIsDisplayed()
        // A warning this version does not know is still a warning.
        onNodeWithText("May not suit everyone. Stop at any time if it does not feel right.").assertIsDisplayed()
        onNodeWithText("Breathing · 1 min").assertExists()
        onNodeWithText("Activity · 8 min · can be skipped").assertExists()

        onNodeWithContentDescription("Back").performClick()
        waitForText("Grounding Through Color")
    }

    @Test
    fun `offline without a copy the list explains itself and recovers`() = runApp {
        server.isOffline = true
        openSessions()
        waitForText("We could not reach ArtNovaX. Check your internet connection and try again.")

        server.isOffline = false
        onNodeWithText("Try again").performClick()
        waitForText("Grounding Through Color")
    }

    @Test
    fun `offline the saved list is shown with a note`() {
        runBlocking { catalog().loadSessions() }
        server.isOffline = true
        runApp {
            openSessions()
            waitForText("Grounding Through Color")
            waitForText("You are offline. This is what we saved last time.")
        }
    }

    @Test
    fun `wide windows show sessions side by side`() = runApp(width = 1_100f) {
        server.sessions += sleep
        openSessions()
        waitForText("Night Sky")

        val first = onNodeWithText("Grounding Through Color").getUnclippedBoundsInRoot()
        val second = onNodeWithText("Night Sky").getUnclippedBoundsInRoot()
        assertTrue(second.left > first.right && second.top == first.top)
    }

    private fun catalog() = server.services(folder = folder.path).catalog

    private fun ComposeUiTest.openSessions() {
        waitForText("Sessions")
        onNode(hasText("Sessions") and hasClickAction()).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(width: Float = 500f, test: ComposeUiTest.() -> Unit) =
        runUiTest(Size(width, 1_000f)) {
            val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
            setContent { App(services) }
            test()
        }
}
