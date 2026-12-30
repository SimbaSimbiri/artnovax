package com.simbiri.artnovax.reminders

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Waits for the planned time while the app is open. */
class DesktopReminders(
    private val clock: Clock = Clock.System,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : ReminderScheduler {
    private val dueReminders = Channel<PlannedReminder>(Channel.CONFLATED)
    val due: Flow<PlannedReminder> = dueReminders.receiveAsFlow()
    private var waiting: Job? = null

    @Synchronized
    override fun plan(reminder: PlannedReminder?) {
        waiting?.cancel()
        waiting = reminder?.let {
            scope.launch {
                // One long delay would be late after the computer has slept.
                while (clock.now() < it.at) delay(CHECK_EVERY)
                // Hours later it would only confuse. The next one is planned anyway.
                if (clock.now() < it.at + STILL_USEFUL) dueReminders.send(it) else dueReminders.send(it.copy(at = MISSED))
            }
        }
    }

    companion object {
        private val CHECK_EVERY = 20.seconds
        private val STILL_USEFUL = 1.hours

        /** Marks a reminder that must not be shown any more. */
        val MISSED = kotlin.time.Instant.DISTANT_PAST
    }
}
