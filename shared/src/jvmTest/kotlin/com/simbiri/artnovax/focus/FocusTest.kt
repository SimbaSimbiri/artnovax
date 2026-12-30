package com.simbiri.artnovax.focus

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.FakeSession
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FocusTest {
    private val folder: File = createTempDirectory("artnovax").toFile()
    private val windowChanges = mutableListOf<Boolean>()

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `the session fills the screen until it is paused or left`() = runApp {
        openSession()
        press("Start")
        choice("Full screen").assertIsOff().performClick()
        choice("Full screen").assertIsOn()
        assertEquals(emptyList(), windowChanges)

        press("Begin")
        waitForText("1 of 2")
        assertEquals(listOf(true), windowChanges)

        press("Pause")
        waitForText("Continue")
        assertEquals(listOf(true, false), windowChanges)
        choice("Full screen").assertIsOn()
        onAllNodes(hasTextExactly("Continue") and hasClickAction())[0].performClick()
        waitForText("Breathe in")
        assertEquals(listOf(true, false, true), windowChanges)

        press("Next"); press("Next")
        waitForText("Before you go")
        assertEquals(3, windowChanges.size)
        press("Finish")
        waitForText("You did it.")
        assertEquals(listOf(true, false, true, false), windowChanges)
        press("Done")

        // Still chosen the next time.
        press("Start")
        choice("Full screen").assertIsOn()
    }

    @Test
    fun `choices are kept on the device and a broken file is ignored`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Default)
        FocusRepository(folder.path, scope).change { copy(isSilent = true) }
        withTimeout(20_000) { while (!folder.resolve("focus.json").exists()) kotlinx.coroutines.delay(5) }
        withTimeout(20_000) { FocusRepository(folder.path, scope).settings.first { it.isSilent } }

        folder.resolve("focus.json").writeText("{broken")
        val repository = FocusRepository(folder.path, scope)
        repository.change { copy(isFullScreen = true) }
        assertEquals(FocusSettings(isFullScreen = true), repository.settings.value)
    }

    @Test
    fun `silence needs the permission of the user`() = runUiTest(Size(600f, 800f)) {
        val silencer = FakeSilencer()
        val repository = FocusRepository(folder = null, CoroutineScope(Dispatchers.Default))
        setContent {
            val settings by repository.settings.collectAsState()
            FocusChoices(settings, repository::change, silencer)
        }

        choice("Silence notifications").assertIsOff().performClick()
        waitForText("Allow Do Not Disturb?")
        press("Cancel")
        assertEquals(0, silencer.opened)
        assertEquals(false, repository.settings.value.isSilent)

        choice("Silence notifications").performClick()
        press("Open settings")
        assertEquals(1, silencer.opened)
        // Without the permission it stays off, whatever was chosen.
        choice("Silence notifications").assertIsOff()
        silencer.isAllowed = true
        choice("Silence notifications").assertIsOn().performClick()
        choice("Silence notifications").assertIsOff()
        assertEquals(1, silencer.opened)
    }

    @Test
    fun `devices that cannot silence do not offer it`() = runApp {
        openSession()
        press("Start")
        choice("Full screen")
        assertTrue(onAllNodes(hasText("Silence notifications")).fetchSemanticsNodes().isEmpty())
    }

    private class FakeSilencer : Silencer {
        var opened = 0
        override val isSupported = true
        override var isAllowed by mutableStateOf(false)

        override fun openSettings() {
            opened++
        }
    }

    private fun ComposeUiTest.openSession() {
        press("Sessions")
        waitForText("Evening Calm")
        onNode(hasText("Evening Calm") and hasClickAction()).performClick()
    }

    private fun ComposeUiTest.choice(label: String) = onNode(hasText(label) and isToggleable()).performScrollToIfNeeded()

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToIfNeeded() =
        try {
            performScrollTo()
        } catch (_: AssertionError) {
            this
        }

    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performScrollToIfNeeded().performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_100f)) {
        val server = FakeServer().apply {
            sessions = listOf(FakeSession("1", "Evening Calm", listOf("FOCUS"), steps = listOf("BREATHING", "PROMPT")))
        }
        val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        setContent { CompositionLocalProvider(LocalFullScreen provides { windowChanges += it }) { App(services) } }
        test()
    }
}
