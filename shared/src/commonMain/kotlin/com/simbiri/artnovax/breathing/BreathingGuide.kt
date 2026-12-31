package com.simbiri.artnovax.breathing

import androidx.compose.animation.core.FastOutSlowInEasing
import kotlinx.serialization.Serializable

/** The rhythm and look of a breathing step, in seconds. */
@Serializable
data class BreathingGuide(
    /** As text, so that a new shape on the server does not break older apps. */
    val shape: String = BreathingShape.CIRCLE.name,
    val inhaleSeconds: Int = 4,
    val holdSeconds: Int = 0,
    val exhaleSeconds: Int = 6,
    /** Holding after breathing out. */
    val restSeconds: Int = 0,
) {
    val look: BreathingShape get() = BreathingShape.entries.find { it.name == shape } ?: BreathingShape.CIRCLE

    val includesHolding: Boolean get() = holdSeconds > 0 || restSeconds > 0

    val roundMillis: Long get() = BreathPhase.entries.sumOf { secondsOf(it) } * 1_000L

    fun secondsOf(phase: BreathPhase): Int = when (phase) {
        BreathPhase.IN -> inhaleSeconds.coerceAtLeast(1)
        BreathPhase.HOLD -> holdSeconds.coerceAtLeast(0)
        BreathPhase.OUT -> exhaleSeconds.coerceAtLeast(1)
        BreathPhase.REST -> restSeconds.coerceAtLeast(0)
    }

    /** Keeps times that are safe without someone present. The server has the same limits. */
    fun with(
        phase: BreathPhase,
        seconds: Int,
    ): BreathingGuide {
        val allowed = seconds.coerceIn(phase.range)
        return when (phase) {
            BreathPhase.IN -> copy(inhaleSeconds = allowed)
            BreathPhase.HOLD -> copy(holdSeconds = allowed)
            BreathPhase.OUT -> copy(exhaleSeconds = allowed)
            BreathPhase.REST -> copy(restSeconds = allowed)
        }
    }

    fun hasRhythmOf(other: BreathingGuide): Boolean = copy(shape = other.shape) == other

    /** What the user should do after so much time, which may be many rounds. */
    fun momentAt(
        millis: Long,
    ): BreathMoment {
        var left = millis.coerceAtLeast(0) % roundMillis
        for (phase in BreathPhase.entries) {
            val length = secondsOf(phase) * 1_000L
            if (left < length) {
                return BreathMoment(phase, left / length.toFloat(), secondsLeft = ((length - left + 999) / 1_000).toInt())
            }
            left -= length
        }
        error("The phases are as long as a round.")
    }

    companion object {
        /** Slow, but without any holding. */
        val CALM = BreathingGuide()
        val EVEN = BreathingGuide(inhaleSeconds = 5, exhaleSeconds = 5)
        val BOX = BreathingGuide(BreathingShape.SQUARE.name, 4, 4, 4, 4)
        val LONG_OUT = BreathingGuide(BreathingShape.FLOWER.name, 4, 7, 8, 0)
    }
}

enum class BreathingShape { CIRCLE, SQUARE, FLOWER }

enum class BreathPhase(
    val range: IntRange,
) {
    IN(2..10),
    HOLD(0..10),
    OUT(2..15),
    REST(0..10),
}

data class BreathMoment(
    val phase: BreathPhase,
    /** From 0 to 1. */
    val progress: Float,
    val secondsLeft: Int,
) {
    /** How full the lungs are, from 0 to 1. */
    val fullness: Float
        get() = when (phase) {
            BreathPhase.IN -> FastOutSlowInEasing.transform(progress)
            BreathPhase.HOLD -> 1f
            BreathPhase.OUT -> 1f - FastOutSlowInEasing.transform(progress)
            BreathPhase.REST -> 0f
        }
}
