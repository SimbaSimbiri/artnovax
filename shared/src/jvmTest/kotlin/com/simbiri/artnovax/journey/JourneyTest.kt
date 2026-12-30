package com.simbiri.artnovax.journey

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.drawing.StrokePoint
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.Drawing
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.player.RunStatus
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class JourneyTest {
    private val server = FakeServer()
    private val folder: File = createTempDirectory("artnovax").toFile()
    private val today = LocalDate(2026, 12, 29)

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `streaks count local days and survive until a day is missed`() {
        // Late in the evening in Nairobi, which is another day in UTC.
        fun day(day: String) = past("2026-12-${day}T01:30:00+03:00")
        assertEquals(3, Journey.of(listOf(day("26"), day("27"), day("28"), day("28")), today).currentStreakDays)
        assertEquals(0, Journey.of(listOf(day("25"), day("26"), day("27")), today).currentStreakDays)
        assertEquals(3, Journey.of(listOf(day("20"), day("21"), day("22"), day("28")), today).longestStreakDays)

        val unfinished = past("2026-12-29T10:00:00+03:00", status = RunStatus.ABANDONED)
        val journey = Journey.of(listOf(unfinished), today)
        assertEquals(0, journey.currentStreakDays)
        assertEquals(0, journey.completedSessions)
        assertEquals(1, journey.runs.size)
    }

    @Test
    fun `better moods are only mentioned when they are clear`() {
        fun journey(vararg after: Int) = Journey.of(
            after.mapIndexed { index, mood -> past("2026-12-0${index + 1}T10:00:00Z").copy(moodBefore = 3, moodAfter = mood) }, today,
        )
        assertFalse(journey(5, 5).feelsBetterAfterwards)
        assertTrue(journey(4, 4, 3).feelsBetterAfterwards)
        assertFalse(journey(2, 3, 2).feelsBetterAfterwards)
        assertEquals(listOf(1, 2), journey(1, 2).moods.map { it.after })
    }

    @Test
    fun `history combines all pages and what was not sent yet`() = runBlocking {
        repeat(120) { store("server-$it", "2026-0${1 + it / 28}-${(it % 28 + 1).toString().padStart(2, '0')}T10:00:00+03:00") }
        val services = services()
        assertEquals(ApiResult.Success(Unit), services.journey.load())
        assertEquals(120, services.journey.history.first()?.size)

        server.isOffline = true
        services.runs.save(finishedRun())
        assertEquals(121, services.journey.history.first()?.size)
        assertEquals(ApiResult.Failure(ApiError.Offline), services.journey.load())

        // Offline and after a restart, everything is still there.
        delay(300)
        val restarted = services()
        restarted.runs.unfinishedRun("x")
        restarted.journey.load()
        assertEquals(121, restarted.journey.history.first()?.size)
    }

    @Test
    fun `a session deleted on another device disappears here too`() = runBlocking {
        val services = services()
        val run = finishedRun()
        services.runs.save(run, thenSync = true)
        withTimeout(20_000) { while (run.id !in server.storedRuns) delay(10) }
        services.journey.load()
        assertEquals(1, services.journey.history.first()?.size)

        server.storedRuns.clear()
        services.journey.load()

        assertEquals(emptyList(), services.journey.history.first())
        assertNull(services.journey.localRun(run.id))
        assertEquals(listOf("history"), files())
    }

    @Test
    fun `the journey shows past sessions with drawings and deletes them`() {
        val run = finishedRun()
        runBlocking {
            services().run { runs.save(run, thenSync = true); runs.saveDrawing(run, "step", Drawing(listOf(line), page = null)) }
            withTimeout(20_000) { while (run.id !in server.storedRuns || files().size < 2) delay(10) }
        }
        store("other", "2026-01-05T10:00:00+03:00")

        runApp {
            press("Journey")
            waitForText("How you felt")
            waitForText("From Low to Good")
            waitForText("5 Jan 2026 · 2 min")
            onNodeWithText("Color Walk").performScrollTo().performClick()

            waitForText("Remember the sea")
            waitUntil(timeoutMillis = 20_000) {
                onAllNodes(hasContentDescription("Your drawing for Draw the sea")).fetchSemanticsNodes().isNotEmpty()
            }
            server.isOffline = true
            press("Delete this from my journey"); press("Delete")
            waitForText("You are offline. Connect to the internet to delete this everywhere.")

            server.isOffline = false
            press("Delete this from my journey"); press("Delete")
            waitForText("Past sessions")
            waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText("Color Walk")).fetchSemanticsNodes().isEmpty() }
            assertEquals(setOf("other"), server.storedRuns.keys)
            waitUntil(timeoutMillis = 20_000) { files() == listOf("history") }

            onNodeWithText("Stored").performClick()
            waitForText("Drawings and texts are only on the device where you made them.")
        }
    }

    private val line = Stroke(
        DrawingTool.PENCIL, androidx.compose.ui.graphics.Color.Black, 10f, listOf(StrokePoint(10f, 10f), StrokePoint(300f, 200f)),
    )

    private fun past(startedAt: String, status: RunStatus = RunStatus.COMPLETED) =
        PastRun(startedAt, "Color Walk", status, startedAt, activeSeconds = 120)

    private fun store(id: String, startedAt: String) {
        server.storedRuns[id] = Instant.parse(startedAt) to
            """{"id":"$id","sessionTitle":"Stored","status":"COMPLETED","startedAt":"$startedAt","activeSeconds":120,"new":1}"""
    }

    private fun finishedRun(): Run {
        val step = SessionStep("step", 0, "Draw the sea", "Draw.", "It helps.", "DRAWING", 60)
        val session = SessionDetails("s", "Color Walk", "Walk.", intensity = "GENTLE", modules = listOf(step), estimatedDurationMinutes = 1)
        return Run.of(session, "user-1").copy(stage = RunStage.STEPS).changeStep().change {
            copy(
                stage = RunStage.DONE, status = RunStatus.COMPLETED, endedAt = Run.now(),
                moodBefore = 2, moodAfter = 4, reflection = "Remember the sea",
            )
        }
    }

    private suspend fun services() = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        .also { withTimeout(20_000) { it.runs.unfinishedRunWhenSignedIn() } }

    private suspend fun com.simbiri.artnovax.player.RunRepository.unfinishedRunWhenSignedIn() {
        while (newRun(finishedRun().session) == null) delay(5)
        unfinishedRun("none")
    }

    /** Without the reminder settings, which do not belong to sessions. */
    private fun files() = folder.resolve("runs/user-1").list().orEmpty().sorted() - "reminders"

    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_400f)) {
        val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        setContent { App(services) }
        test()
    }
}
