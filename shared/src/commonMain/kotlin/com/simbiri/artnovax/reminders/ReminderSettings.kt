package com.simbiri.artnovax.reminders

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.ExperimentalTransitionHandlerApi
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** When to remind the user. Times are local, such as 19:30. Everything is off at first. */
@Serializable
data class ReminderSettings(
    val reminderEnabled: Boolean = false,
    val frequency: Frequency = Frequency.DAILY,
    /** Only used for weekly reminders. */
    val weeklyDay: Day = Day.SUNDAY,
    val reminderTime: String = "19:00",
    val quietFrom: String = "22:00",
    val quietUntil: String = "07:00",
    /** One message after seven days without practice. */
    val nudgeEnabled: Boolean = false,
    val timeZone: String = "UTC",
) {
    enum class Frequency { DAILY, WEEKLY }

    /** The names are those of the server. */
    enum class Day { MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY }

    val time: LocalTime get() = LocalTime.parse(reminderTime)

    /**
     * The server refuses reminders within quiet hours. A time that the user
     * chose is never unwanted, so the quiet hours give way.
     */
    fun withoutConflict(): ReminderSettings {
        val from = LocalTime.parse(quietFrom)
        val until = LocalTime.parse(quietUntil)
        val isQuiet = when {
            from == until -> false
            from < until -> time in from..<until
            else -> time >= from || time < until
        }
        return if (isQuiet) copy(quietFrom = reminderTime, quietUntil = reminderTime) else this
    }

    /**
     * The next notification after [now], following the rules of the server.
     * Days on which the user already practiced are left out.
     */
    fun next(
        now: Instant,
        lastPracticedAt: Instant?,
        zone: TimeZone,
    ): PlannedReminder? = listOfNotNull(
        nextReminder(now, lastPracticedAt, zone)?.let { PlannedReminder(it, PlannedReminder.Kind.REMINDER) },
        nextNudge(now, lastPracticedAt, zone)?.let { PlannedReminder(it, PlannedReminder.Kind.NUDGE) },
    ).minByOrNull { it.at }

    private fun nextReminder(
        now: Instant,
        lastPracticedAt: Instant?,
        zone: TimeZone,
    ): Instant? {
        if (!reminderEnabled) return null
        val practicedOn = lastPracticedAt?.toLocalDateTime(zone)?.date

        return generateSequence(now.toLocalDateTime(zone).date) { it.plus(1, DateTimeUnit.DAY) }
            .filter { frequency == Frequency.DAILY || it.dayOfWeek == DayOfWeek.entries[weeklyDay.ordinal] }
            .filter { it != practicedOn }
            .map { it.atReminderTime(zone) }
            .first { it > now }
    }

    private fun nextNudge(
        now: Instant,
        lastPracticedAt: Instant?,
        zone: TimeZone,
    ): Instant? {
        if (!nudgeEnabled || lastPracticedAt == null) return null
        val date = lastPracticedAt.toLocalDateTime(zone).date.plus(DAYS_BEFORE_NUDGE, DateTimeUnit.DAY)
        return date.atReminderTime(zone).takeIf { it > now }
    }

    /** A time that a change of the clock leaves out counts as shortly after. */
    @OptIn(ExperimentalTransitionHandlerApi::class)
    private fun LocalDate.atReminderTime(zone: TimeZone): Instant =
        atTime(time).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)
}

// Not in a private companion, which would hide the serializer.
private const val DAYS_BEFORE_NUDGE = 7

data class PlannedReminder(
    val at: Instant,
    val kind: Kind,
) {
    enum class Kind { REMINDER, NUDGE }
}

/** Shows a notification at a planned time, as each platform does it. */
fun interface ReminderScheduler {
    /** Replaces what was planned before. Null cancels it. */
    fun plan(reminder: PlannedReminder?)
}
