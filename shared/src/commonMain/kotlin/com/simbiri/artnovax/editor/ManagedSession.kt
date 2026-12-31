package com.simbiri.artnovax.editor

import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.video.YouTubeVideo
import kotlinx.serialization.Serializable

/** One version of a session, as those who create sessions see it. */
@Serializable
data class ManagedSession(
    val id: String,
    val authorId: String,
    val title: String,
    val description: String,
    val tagline: String? = null,
    val status: String,
    val version: Int,
    val therapeuticPriority: String,
    val intensity: String,
    val locale: String,
    val goalTags: List<String> = emptyList(),
    val contraindications: List<String> = emptyList(),
    val cultureTags: List<String> = emptyList(),
    /** Empty in lists, which only have [moduleCount]. */
    val modules: List<ManagedStep> = emptyList(),
    val moduleCount: Int,
    val estimatedDurationMinutes: Int,
    val coverAsset: MediaFile? = null,
) {
    val steps: List<ManagedStep> get() = modules.sortedBy { it.orderIndex }

    /** Null for a stage that this version does not know. */
    val stage: Stage? get() = Stage.entries.find { it.name == status }

    val info: SessionInfo
        get() = SessionInfo(
            title, description, tagline, therapeuticPriority, intensity, locale, goalTags, contraindications, cultureTags,
        )
}

enum class Stage { DRAFT, IN_REVIEW, PUBLISHED, ARCHIVED }

@Serializable
data class ManagedStep(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val goal: String,
    val instructions: String,
    val whyThisHelps: String,
    val modality: String,
    val estimatedDurationSeconds: Int,
    val isSkippable: Boolean = false,
    val isRepeatable: Boolean = true,
    val videoUrl: String? = null,
    val breathing: BreathingGuide? = null,
    val assets: List<MediaFile> = emptyList(),
) {
    val content: StepContent
        get() = StepContent(
            title, goal, instructions, whyThisHelps, modality, estimatedDurationSeconds, isSkippable, isRepeatable, videoUrl,
            breathing,
        )
}

/**
 * Everything about a session except for its steps. Contains what the editor
 * does not show too, because saving replaces all of it.
 */
@Serializable
data class SessionInfo(
    val title: String,
    val description: String,
    val tagline: String? = null,
    val therapeuticPriority: String = "MENTAL_HEALTH",
    val intensity: String,
    val locale: String = "en",
    val goalTags: List<String>,
    val contraindications: List<String>,
    val cultureTags: List<String> = emptyList(),
)

@Serializable
data class StepContent(
    val title: String,
    val goal: String,
    val instructions: String,
    val whyThisHelps: String,
    val modality: String,
    val estimatedDurationSeconds: Int,
    val isSkippable: Boolean = false,
    val isRepeatable: Boolean = true,
    val videoUrl: String? = null,
    /** Null for everything but breathing. */
    val breathing: BreathingGuide? = null,
)

/** What keeps a draft from being reviewed. The server has the same rules. */
sealed interface Gap {
    data object NoDescription : Gap

    data object NoGoal : Gap

    data object WrongStepCount : Gap

    data object TooLong : Gap

    /** Users must know beforehand that a step includes holding their breath. */
    data object NoHoldingCaution : Gap

    data class UnfinishedStep(val number: Int) : Gap
}

object EditorRules {
    const val MIN_TITLE = 3
    const val MAX_TITLE = 150
    const val MAX_TAGLINE = 255
    const val MAX_DESCRIPTION = 5_000
    const val MAX_STEP_GOAL = 500
    const val MAX_INSTRUCTIONS = 10_000
    const val MAX_WHY = 2_000
    const val MAX_STEP_MINUTES = 60
    const val MIN_STEPS = 3
    const val MAX_STEPS = 7
    private const val MIN_STEP_SECONDS = 10
    private const val MIN_SESSION_SECONDS = 60
    private const val MAX_SESSION_SECONDS = 7_200

    fun gapsOf(
        session: ManagedSession,
    ): List<Gap> = buildList {
        val seconds = session.steps.sumOf { it.estimatedDurationSeconds }

        if (session.description.isBlank()) add(Gap.NoDescription)
        if (session.goalTags.isEmpty()) add(Gap.NoGoal)
        if (session.steps.size !in MIN_STEPS..MAX_STEPS) add(Gap.WrongStepCount)
        session.steps.forEachIndexed { index, step -> if (!isComplete(step)) add(Gap.UnfinishedStep(index + 1)) }
        val includesHolding = session.steps.any { it.breathing?.includesHolding == true }
        if (includesHolding && Caution.BREATH_HOLDING.name !in session.contraindications) add(Gap.NoHoldingCaution)
        // A session that is too short has unfinished steps or too few of them.
        if (seconds > MAX_SESSION_SECONDS) add(Gap.TooLong)
        if (isEmpty() && seconds < MIN_SESSION_SECONDS) add(Gap.UnfinishedStep(1))
    }

    private fun isComplete(
        step: ManagedStep,
    ): Boolean = step.goal.isNotBlank() && step.instructions.isNotBlank() && step.whyThisHelps.isNotBlank() &&
        step.estimatedDurationSeconds >= MIN_STEP_SECONDS &&
        (step.modality != Activity.GUIDED_VIDEO.name || step.videoUrl?.let(YouTubeVideo::of) != null)
}

/** What the server allows someone to do. It checks again. */
class EditorRights(
    private val account: Account,
) {
    val canCreate: Boolean get() = account.userType in AUTHORS
    val canReview: Boolean get() = account.userType in REVIEWERS

    fun isMine(session: ManagedSession): Boolean = session.authorId == account.userId

    fun canEdit(session: ManagedSession): Boolean = canCreate && isMine(session) && session.stage == Stage.DRAFT

    /** Nobody approves their own work. */
    fun canDecide(session: ManagedSession): Boolean =
        canReview && !isMine(session) && session.stage == Stage.IN_REVIEW

    fun canArchive(session: ManagedSession): Boolean = canReview && session.stage == Stage.PUBLISHED

    fun canRevise(session: ManagedSession): Boolean =
        canCreate && isMine(session) && (session.stage == Stage.PUBLISHED || session.stage == Stage.ARCHIVED)

    private companion object {
        val REVIEWERS = setOf("ADMIN_EXEC", "DEV")
        val AUTHORS = REVIEWERS + "PSYCHOLOGIST"
    }
}

/** Names of the server, in the order in which the editor offers them. */
internal val GOAL_CHOICES = Goal.entries

/** Audio needs an upload, which the editor cannot do yet. */
internal val ACTIVITY_CHOICES = Activity.entries - Activity.GUIDED_AUDIO
