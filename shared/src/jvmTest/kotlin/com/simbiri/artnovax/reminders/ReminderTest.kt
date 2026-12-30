package com.simbiri.artnovax.reminders

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.simbiri.artnovax.App
import com.simbiri.artnovax.AppServices
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.TimeZoneContext
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class ReminderTest {
    private val server = FakeServer()
    private val store = MemorySessionStore(FakeServer.session())
    private val folder: File = createTempDirectory("artnovax").toFile()
    private val nairobi = TimeZoneContext.System.get("Africa/Nairobi")

    /** A Tuesday at 18:00 in Nairobi. */
    private val now = Instant.parse("2026-12-29T15:00:00Z")
    private val daily = ReminderSettings(reminderEnabled = true)

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `daily reminders come at the local time and skip days with practice`() {
        assertEquals(Instant.parse("2026-12-29T16:00:00Z"), daily.at(now)?.at)
        assertEquals(Instant.parse("2026-12-30T16:00:00Z"), daily.at(now + 2.hours)?.at)
        assertEquals(Instant.parse("2026-12-30T16:00:00Z"), daily.at(now, practiced = now - 3.hours)?.at)
        assertEquals(Instant.parse("2026-12-29T16:00:00Z"), daily.at(now, practiced = now - 1.days)?.at)
        assertNull(ReminderSettings().at(now))
    }

    @Test
    fun `weekly reminders come on the chosen day`() {
        val weekly = daily.copy(frequency = ReminderSettings.Frequency.WEEKLY, weeklyDay = ReminderSettings.Day.FRIDAY)
        assertEquals(Instant.parse("2027-01-01T16:00:00Z"), weekly.at(now)?.at)
        // Practicing on that day moves it by a week.
        assertEquals(
            Instant.parse("2027-01-08T16:00:00Z"),
            weekly.at(Instant.parse("2027-01-01T10:00:00Z"), practiced = Instant.parse("2027-01-01T09:00:00Z"))?.at,
        )
    }

    @Test
    fun `a break leads to one message only`() {
        val nudge = ReminderSettings(nudgeEnabled = true)
        val practiced = now - 2.days
        assertEquals(PlannedReminder(Instant.parse("2027-01-03T16:00:00Z"), PlannedReminder.Kind.NUDGE), nudge.at(now, practiced))
        assertNull(nudge.at(now + 6.days, practiced))
        assertNull(nudge.at(now))
    }

    @Test
    fun `quiet hours give way to the chosen time`() {
        assertEquals(daily, daily.withoutConflict())
        val late = daily.copy(reminderTime = "22:30").withoutConflict()
        assertEquals(late.quietFrom, late.quietUntil)
        assertEquals("06:59", daily.copy(reminderTime = "06:59").withoutConflict().quietFrom)
        assertEquals("22:00", daily.copy(reminderTime = "07:00").withoutConflict().quietFrom)
    }

    @Test
    fun `reminders are planned offline, survive a restart, and are sent later`() = runBlocking {
        server.isOffline = true
        services().reminders.change(daily.copy(reminderTime = "23:15"))
        assertTrue("\"reminderEnabled\":false" in server.reminders)

        server.planned.clear()
        val restarted = services()
        restarted.reminders.planAgain()
        assertNotNull(server.planned.last())
        assertEquals("23:15", restarted.reminders.saved.value?.settings?.reminderTime)

        server.isOffline = false
        restarted.reminders.exchange()
        assertTrue("\"reminderTime\":\"23:15\"" in server.reminders)
        assertEquals(true, restarted.reminders.saved.value?.isSent)
    }

    @Test
    fun `settings of another device are taken over`() = runBlocking {
        server.reminders = server.reminders.replace("\"reminderEnabled\":false", "\"reminderEnabled\":true")
        val services = services()
        withTimeout(20_000) { services.reminders.next.first { it != null } }
        Unit
    }

    @Test
    fun `practicing today moves the reminder, and logging out ends it`() = runBlocking {
        val services = services()
        services.reminders.change(daily.copy(reminderTime = "23:59"))
        val before = assertNotNull(server.planned.last())
        val session = SessionDetails("s", "Color Walk", "Walk.", intensity = "GENTLE", estimatedDurationMinutes = 1)
        services.runs.save(services.runs.newRun(session)!!.copy(stage = RunStage.STEPS))
        withTimeout(20_000) { while (server.planned.last()!!.at <= before.at) delay(10) }

        services.accounts.logOut()
        withTimeout(20_000) { while (server.planned.last() != null) delay(10) }
    }

    @Test
    fun `computers wait for the time and skip what they slept through`() = runBlocking {
        var time = Clock.System.now()
        val clock = object : Clock { override fun now() = time }
        val reminders = DesktopReminders(clock)
        val planned = PlannedReminder(time - 1.seconds, PlannedReminder.Kind.REMINDER)
        reminders.plan(planned)
        assertEquals(planned, withTimeout(5_000) { reminders.due.first() })

        time += 3.hours
        reminders.plan(planned)
        assertEquals(DesktopReminders.MISSED, withTimeout(5_000) { reminders.due.first() }.at)
        time += 1.minutes
    }

    @Test
    fun `reminders are set up on the page`() = runUiTest(Size(600f, 1_000f)) {
        val services = server.services(store, folder.path)
        setContent { App(services) }
        press("Me"); press("Reminders")
        waitForText("Remind me to practice")
        onNodeWithText("Once a week").assertDoesNotExist()

        onNode(hasText("Remind me to practice") and isToggleable()).performClick()
        press("Once a week"); press("Wed")
        waitForText("Next: Wed", substring = true)
        press("Time: 19:00")
        waitForText("When should we remind you?")
        press("Save")
        waitUntil(timeoutMillis = 20_000) { "WEDNESDAY" in server.reminders && "\"reminderEnabled\":true" in server.reminders }
    }

    private fun ReminderSettings.at(now: Instant, practiced: Instant? = null) = next(now, practiced, nairobi)

    private suspend fun services(): AppServices = server.services(store, folder.path).also {
        withTimeout(20_000) { while (it.accounts.state.value !is AccountState.SignedIn) delay(5) }
        it.reminders.planAgain()
    }

    private fun ComposeUiTest.press(label: String) {
        val button = hasTextExactly(label) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
    }

    private fun ComposeUiTest.waitForText(text: String, substring: Boolean = false) = waitUntil(timeoutMillis = 20_000) {
        onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty()
    }
}
