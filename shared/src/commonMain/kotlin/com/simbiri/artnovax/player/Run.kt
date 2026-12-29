package com.simbiri.artnovax.player

import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.catalog.SessionStep
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.datetime.offsetIn
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * One time that the user goes through a session, saved after every change.
 *
 * It contains the session itself, so it can be continued offline and after
 * the session has been changed or withdrawn.
 */
@Serializable
data class Run(
    val id: String,
    val userId: String,
    val session: SessionDetails,
    val status: RunStatus = RunStatus.IN_PROGRESS,
    val stage: RunStage = RunStage.BEFORE,
    val stepIndex: Int = 0,
    val startedAt: String,
    val endedAt: String? = null,
    /** Moods and rating range from 1 to 5, and are always optional. */
    val moodBefore: Int? = null,
    val moodAfter: Int? = null,
    val rating: Int? = null,
    val reflection: String = "",
    val progress: Map<String, StepProgress> = emptyMap(),
    /** What the user wrote in the steps. It never leaves the device. */
    val texts: Map<String, String> = emptyMap(),
    val updatedAt: String,
    /** The [updatedAt] that the server knows. */
    val syncedAt: String? = null,
) {
    val step: SessionStep? get() = session.steps.getOrNull(stepIndex)
    val isUnfinished: Boolean get() = status == RunStatus.IN_PROGRESS && stage != RunStage.BEFORE
    val isWaitingForSync: Boolean get() = stage != RunStage.BEFORE && syncedAt != updatedAt
    val activeSeconds: Int get() = progress.values.sumOf { it.activeSeconds }

    fun change(
        change: Run.() -> Run,
    ): Run = change().copy(updatedAt = now())

    /** Changes only what the user did in the current step. */
    fun changeStep(
        status: StepStatus? = null,
        addSeconds: Int = 0,
    ): Run {
        val id = step?.id ?: return this
        val before = progress[id]
        val after = StepProgress(
            // Looking at a finished step again does not undo it.
            status = status ?: before?.status ?: StepStatus.STARTED,
            activeSeconds = ((before?.activeSeconds ?: 0) + addSeconds).coerceAtMost(MAX_STEP_SECONDS),
            updatedAt = now(),
        )
        return change { copy(progress = progress + (id to after)) }
    }

    companion object {
        const val MAX_REFLECTION_LENGTH = 5_000
        private const val MAX_STEP_SECONDS = 86_400

        @OptIn(ExperimentalUuidApi::class)
        fun of(
            session: SessionDetails,
            userId: String,
        ): Run {
            val now = now()
            return Run(Uuid.random().toString(), userId, session, startedAt = now, updatedAt = now)
        }

        /** With the local offset, which tells the server the user's day. */
        fun now(): String {
            val instant = Clock.System.now()
            val offset = instant.offsetIn(TimeZoneContext.System.currentTimeZone())
            return instant.format(DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET, offset)
        }
    }
}

@Serializable
data class StepProgress(
    val status: StepStatus,
    val activeSeconds: Int,
    val updatedAt: String,
)

/** The names are those of the server. */
enum class RunStatus { IN_PROGRESS, COMPLETED, ABANDONED }

enum class StepStatus { STARTED, COMPLETED, SKIPPED }

enum class RunStage { BEFORE, STEPS, AFTER, DONE }
