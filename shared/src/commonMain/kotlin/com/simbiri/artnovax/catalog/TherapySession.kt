package com.simbiri.artnovax.catalog

import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.video.YouTubeVideo
import kotlinx.serialization.Serializable

/**
 * A published session as it appears in the list. The categories arrive as
 * text, so that a new one on the server does not break older apps.
 */
@Serializable
data class SessionSummary(
    val id: String,
    val title: String,
    val description: String,
    val tagline: String? = null,
    val intensity: String,
    val goalTags: List<String> = emptyList(),
    val moduleCount: Int,
    val estimatedDurationMinutes: Int,
) {
    val goals: List<Goal> get() = goalTags.mapNotNull { goalOf(it) }
}

@Serializable
data class SessionDetails(
    val id: String,
    val title: String,
    val description: String,
    val tagline: String? = null,
    val intensity: String,
    val goalTags: List<String> = emptyList(),
    val contraindications: List<String> = emptyList(),
    val modules: List<SessionStep> = emptyList(),
    val estimatedDurationMinutes: Int,
    val coverAsset: MediaFile? = null,
) {
    /** Everything that the app can show or play. */
    val media: List<MediaFile> get() = (listOfNotNull(coverAsset) + steps.flatMap { it.assets }).filter { it.isPicture || it.isAudio }

    val goals: List<Goal> get() = goalTags.mapNotNull { goalOf(it) }
    val steps: List<SessionStep> get() = modules.sortedBy { it.orderIndex }

    /** Unknown ones count as OTHER, because a warning must never get lost. */
    val cautions: List<Caution>
        get() = contraindications.map { name -> Caution.entries.find { it.name == name } ?: Caution.OTHER }.distinct()
}

@Serializable
data class SessionStep(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val instructions: String,
    val whyThisHelps: String,
    val modality: String,
    val estimatedDurationSeconds: Int,
    val isSkippable: Boolean = false,
    val videoUrl: String? = null,
    val breathing: BreathingGuide? = null,
    val assets: List<MediaFile> = emptyList(),
) {
    val activity: Activity get() = Activity.entries.find { it.name == modality } ?: Activity.OTHER

    val video: YouTubeVideo? get() = videoUrl?.let(YouTubeVideo::of)

    /** At least one, because "0 min" would look like a mistake. */
    val minutes: Int get() = ((estimatedDurationSeconds + 30) / 60).coerceAtLeast(1)
}

/** What a session is meant to support. */
enum class Goal {
    GROUNDING, STRESS_RELIEF, EMOTIONAL_PROCESSING, RELAXATION, FOCUS, MINDFULNESS, SELF_EXPRESSION,
    COGNITIVE_REHABILITATION, SLEEP_SUPPORT,
}

enum class Intensity { GENTLE, MODERATE, INTENSE }

/** What the user should know before starting. */
enum class Caution {
    HIGH_EMOTIONAL_INTENSITY, TRAUMA_RELATED_CONTENT, GRIEF_RELATED_CONTENT, BREATH_HOLDING, FLASHING_VISUALS,
    LOUD_AUDIO, PHYSICAL_MOVEMENT, OTHER,
}

/** What the user does in a step. */
enum class Activity {
    BREATHING, PROMPT, DRAWING, DOODLING, PAINTING, REFLECTION, JOURNALING, POETRY, AFFIRMATION, GUIDED_AUDIO,
    GUIDED_VIDEO, OTHER,
}

internal fun intensityOf(name: String): Intensity? = Intensity.entries.find { it.name == name }

/** "Other" says nothing useful, so it is left out together with unknown goals. */
private fun goalOf(name: String): Goal? = Goal.entries.find { it.name == name }
