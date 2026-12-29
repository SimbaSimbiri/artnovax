package com.simbiri.artnovax.catalog.ui

import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.catalog.Intensity
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource

internal val Goal.label: StringResource
    get() = when (this) {
        Goal.GROUNDING -> Res.string.goal_grounding
        Goal.STRESS_RELIEF -> Res.string.goal_stress_relief
        Goal.EMOTIONAL_PROCESSING -> Res.string.goal_emotional_processing
        Goal.RELAXATION -> Res.string.goal_relaxation
        Goal.FOCUS -> Res.string.goal_focus
        Goal.MINDFULNESS -> Res.string.goal_mindfulness
        Goal.SELF_EXPRESSION -> Res.string.goal_self_expression
        Goal.COGNITIVE_REHABILITATION -> Res.string.goal_cognitive_rehabilitation
        Goal.SLEEP_SUPPORT -> Res.string.goal_sleep_support
    }

internal val Intensity.label: StringResource
    get() = when (this) {
        Intensity.GENTLE -> Res.string.intensity_gentle
        Intensity.MODERATE -> Res.string.intensity_moderate
        Intensity.INTENSE -> Res.string.intensity_intense
    }

internal val Caution.label: StringResource
    get() = when (this) {
        Caution.HIGH_EMOTIONAL_INTENSITY -> Res.string.caution_high_emotional_intensity
        Caution.TRAUMA_RELATED_CONTENT -> Res.string.caution_trauma
        Caution.GRIEF_RELATED_CONTENT -> Res.string.caution_grief
        Caution.BREATH_HOLDING -> Res.string.caution_breath_holding
        Caution.FLASHING_VISUALS -> Res.string.caution_flashing_visuals
        Caution.LOUD_AUDIO -> Res.string.caution_loud_audio
        Caution.PHYSICAL_MOVEMENT -> Res.string.caution_physical_movement
        Caution.OTHER -> Res.string.caution_other
    }

internal val Activity.label: StringResource
    get() = when (this) {
        Activity.BREATHING -> Res.string.activity_breathing
        Activity.PROMPT -> Res.string.activity_prompt
        Activity.DRAWING -> Res.string.activity_drawing
        Activity.DOODLING -> Res.string.activity_doodling
        Activity.PAINTING -> Res.string.activity_painting
        Activity.REFLECTION -> Res.string.activity_reflection
        Activity.JOURNALING -> Res.string.activity_journaling
        Activity.POETRY -> Res.string.activity_poetry
        Activity.AFFIRMATION -> Res.string.activity_affirmation
        Activity.GUIDED_AUDIO -> Res.string.activity_guided_audio
        Activity.GUIDED_VIDEO -> Res.string.activity_guided_video
        Activity.OTHER -> Res.string.activity_other
    }
