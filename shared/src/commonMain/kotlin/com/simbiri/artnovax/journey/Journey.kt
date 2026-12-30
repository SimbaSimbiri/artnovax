package com.simbiri.artnovax.journey

import com.simbiri.artnovax.player.RunStatus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.time.Instant

/**
 * A summary of all attempts. It follows the rules of the server, but also
 * counts what has not been sent yet.
 */
data class Journey(
    /** Newest first. */
    val runs: List<PastRun>,
    val completedSessions: Int,
    val totalMinutes: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    /** The latest attempts with both moods, oldest first. */
    val moods: List<MoodChange>,
) {
    data class MoodChange(val run: PastRun, val before: Int, val after: Int)

    /** Only told when it is good news and more than chance. */
    val feelsBetterAfterwards: Boolean
        get() = moods.size >= ENOUGH_MOODS && moods.map { it.after - it.before }.average() >= CLEAR_CHANGE

    companion object {
        private const val SHOWN_MOODS = 14
        private const val ENOUGH_MOODS = 3
        private const val CLEAR_CHANGE = 0.3

        fun of(
            runs: List<PastRun>,
            today: LocalDate,
        ): Journey {
            val newestFirst = runs.sortedByDescending { Instant.parse(it.startedAt) }
            val completed = runs.filter { it.status == RunStatus.COMPLETED }
            val streaks = streaksOf(completed.map { it.localDate }.distinct().sorted())

            return Journey(
                runs = newestFirst,
                completedSessions = completed.size,
                // Rounded like each session, so that the numbers on the screen add up.
                totalMinutes = runs.sumOf { it.minutes },
                // Not lost until a whole day has passed without practice.
                currentStreakDays = streaks.lastOrNull()
                    ?.takeIf { it.last() >= today.minus(1, DateTimeUnit.DAY) }?.size ?: 0,
                longestStreakDays = streaks.maxOfOrNull { it.size } ?: 0,
                moods = newestFirst.mapNotNull { run ->
                    if (run.moodBefore == null || run.moodAfter == null) null
                    else MoodChange(run, run.moodBefore, run.moodAfter)
                }.take(SHOWN_MOODS).reversed(),
            )
        }

        private fun streaksOf(
            dates: List<LocalDate>,
        ): List<List<LocalDate>> = dates.fold(emptyList()) { streaks, date ->
            val last = streaks.lastOrNull()
            if (last != null && last.last().plus(1, DateTimeUnit.DAY) == date) {
                streaks.dropLast(1).plusElement(last + date)
            } else {
                streaks.plusElement(listOf(date))
            }
        }
    }
}
