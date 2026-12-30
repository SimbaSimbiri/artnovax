package com.simbiri.artnovax.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Size as AreaSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.simbiri.artnovax.App
import com.simbiri.artnovax.Storage
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.FakeSession
import com.simbiri.artnovax.account.FakeVault
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.drawing.StrokePoint
import com.simbiri.artnovax.runUiTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerTest {
    private val server = FakeServer().apply {
        sessions = listOf(
            FakeSession("1", "Evening Calm", listOf("FOCUS"), steps = listOf("BREATHING", "DRAWING", "JOURNALING")),
        )
    }
    private val folder: File = createTempDirectory("artnovax").toFile()

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `a whole session is played and reaches the server`() = runApp {
        openSession()
        press("Start")
        press("Low")
        press("Begin")

        waitForText("1 of 3")
        waitForText("Breathe in")
        press("Next")
        draw()
        press("Next")
        write("My quiet thoughts")
        press("Skip")

        waitForText("Before you go")
        press("Good")
        write("Colors help me")
        press("Very")
        press("Finish")
        waitForText("You did it.")
        waitForRun("COMPLETED")

        val run = lastRun()
        assertEquals(2, run.number("moodBefore"))
        assertEquals(4, run.number("moodAfter"))
        assertEquals(5, run.number("rating"))
        assertEquals("Colors help me", run.text("reflectionNote"))
        val steps = run.getValue("modules").jsonArray.map { it.jsonObject.text("status") }
        assertEquals(listOf("COMPLETED", "COMPLETED", "SKIPPED"), steps)
        // What is written in a step is only for the user.
        assertFalse(server.runs.any { "quiet thoughts" in it.second })
        assertEquals(1, server.runs.map { it.first }.distinct().size)

        press("Done")
        waitForText("Start")
    }

    @Test
    fun `a session continues after the app was closed, with drawing and text`() {
        runApp {
            openSession()
            press("Start"); press("Begin"); press("Next")
            draw()
            waitForFile(".drawing")
            press("Next")
            write("Half a thought")
            waitUntil(timeoutMillis = 20_000) { savedRun()?.texts?.values?.contains("Half a thought") == true }
        }
        // As after a crash, and without internet.
        server.isOffline = true
        runApp {
            openSession()
            press("Continue")
            waitForText("3 of 3")
            waitForText("Half a thought")
            press("Back")
            waitForText("Undo")
            onNodeWithText("Undo").assertIsEnabled()
            press("Undo")
            onNodeWithText("Undo").assertIsNotEnabled()
        }
    }

    @Test
    fun `what was done offline is sent later`() {
        runApp { openSession() }
        server.isOffline = true
        runApp {
            openSession()
            press("Start"); press("Begin"); press("Next"); press("Next"); press("Next")
            press("Finish")
            waitForText("You did it.")
            waitUntil(timeoutMillis = 20_000) { savedRun()?.status == RunStatus.COMPLETED }
        }
        assertTrue(server.runs.isEmpty())

        server.isOffline = false
        runApp { waitForRun("COMPLETED") }
        waitFor { savedRun()?.isWaitingForSync == false }
    }

    @Test
    fun `starting over ends the first attempt`() = runApp {
        openSession()
        press("Start"); press("Begin")
        waitForText("1 of 3")
        onNodeWithContentDescription("Close. You can continue later.").performClick()
        press("Start over")
        press("Begin")
        waitForRun("ABANDONED")
        waitUntil(timeoutMillis = 20_000) { server.runs.map { it.first }.distinct().size == 2 }
    }

    @Test
    fun `pausing hides the step`() = runApp {
        openSession()
        press("Start"); press("Begin")
        press("Pause")
        waitForText("Take the time you need. Everything is saved.")
        onNodeWithText("Next").assertDoesNotExist()
        // The other one is in the top row.
        onAllNodes(hasText("Continue") and hasClickAction())[1].performClick()
        waitForText("Next")
    }

    @Test
    fun `saved files cannot be read and drawings stay exact`() {
        val stroke = Stroke(DrawingTool.MARKER, Color(0xFF2F5D8A), 14f, listOf(StrokePoint(1.5f, 2f, 0.25f), StrokePoint(-3f, 900.1f)))
        val saved = DrawingFile.of(Drawing(listOf(stroke), AreaSize(800f, 600f))).toDrawing()
        assertEquals(listOf(stroke), saved.strokes)
        assertEquals(AreaSize(800f, 600f), saved.page)

        val upper = stroke.copy(opacity = 0.5f, layer = 2)
        val layered = Json.decodeFromString<DrawingFile>(
            Json.encodeToString(DrawingFile.of(Drawing(listOf(stroke, upper), null, hiddenLayers = setOf(0))))
        ).toDrawing()
        assertEquals(listOf(stroke, upper), layered.strokes)
        assertEquals(listOf(upper), layered.visibleStrokes)

        // From before opacity and layers existed.
        val old = Json.decodeFromString<DrawingFile>(
            """{"strokes":[{"tool":"PENCIL","color":-16777216,"width":14.0,"points":[10,20,100]}],"pageWidth":800.0,"pageHeight":600.0}"""
        ).toDrawing().visibleStrokes.single()
        assertEquals(1f to 0, old.opacity to old.layer)

        runApp {
            openSession()
            press("Start"); press("Begin"); press("Next"); press("Next")
            write("Secret words")
            waitUntil(timeoutMillis = 20_000) { savedRun()?.texts?.values?.contains("Secret words") == true }
        }
        assertFalse(files().any { "Secret words" in it.readBytes().decodeToString() })
    }

    private fun files() = folder.resolve("runs/user-1").listFiles().orEmpty().toList()

    private fun savedRun(): Run? = RunFiles(Storage(folder.path, FakeVault))
        .readRuns("user-1").maxByOrNull { it.updatedAt }

    private fun lastRun(): JsonObject = Json.parseToJsonElement(server.runs.last().second).jsonObject

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun JsonObject.number(name: String) = getValue(name).jsonPrimitive.int

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Waited too long." }
            Thread.sleep(20)
        }
    }

    private fun ComposeUiTest.waitForRun(status: String) =
        waitUntil(timeoutMillis = 20_000) { server.runs.any { "\"status\":\"$status\",\"startedAt\"" in it.second } }

    private fun ComposeUiTest.waitForFile(ending: String) =
        waitUntil(timeoutMillis = 20_000) { files().any { it.name.endsWith(ending) } }

    private fun ComposeUiTest.openSession() {
        waitForText("Sessions")
        onNode(hasText("Sessions") and hasClickAction()).performClick()
        waitForText("Evening Calm")
        onNodeWithText("Evening Calm").performClick()
        waitForText("Steps")
    }

    private fun ComposeUiTest.draw() {
        waitUntil(timeoutMillis = 20_000) {
            onAllNodes(hasContentDescription("Drawing area")).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Drawing area").performTouchInput {
            down(Offset(50f, 50f)); moveTo(Offset(200f, 120f)); up()
        }
    }

    private fun ComposeUiTest.write(text: String) {
        waitForText("Write here")
        onNode(hasSetTextAction()).performScrollTo().performTextInput(text)
    }

    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_100f)) {
        val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        setContent { App(services) }
        test()
    }
}
