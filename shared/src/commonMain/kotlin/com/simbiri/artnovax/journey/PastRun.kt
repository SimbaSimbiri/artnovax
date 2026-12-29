package com.simbiri.artnovax.journey

import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.serialization.Serializable

/**
 * One attempt at a session, from this or another device. The names are those
 * of the server.
 */
@Serializable
data class PastRun(
    val id: String,
    val sessionTitle: String,
    val status: RunStatus,
    val startedAt: String,
    val activeSeconds: Int,
    val moodBefore: Int? = null,
    val moodAfter: Int? = null,
    val rating: Int? = null,
    val reflectionNote: String? = null,
) {
    /** Where the user was at the time, not where they are now. */
    val localTime: LocalDateTime
        get() = DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET.parse(startedAt).toLocalDateTime()
    val localDate: LocalDate get() = localTime.date

    /** Rounded, and at least one for a session that was finished. */
    val minutes: Int
        get() = ((activeSeconds + 30) / 60).coerceAtLeast(if (status == RunStatus.COMPLETED) 1 else 0)

    companion object {
        fun of(run: Run) = PastRun(
            id = run.id,
            sessionTitle = run.session.title,
            status = run.status,
            startedAt = run.startedAt,
            activeSeconds = run.activeSeconds,
            moodBefore = run.moodBefore,
            moodAfter = run.moodAfter,
            rating = run.rating,
            reflectionNote = run.reflection.trim().ifEmpty { null },
        )
    }
}
