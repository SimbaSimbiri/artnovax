package com.simbiri.artnovax.drawingtest

import kotlin.math.roundToInt

/**
 * How smoothly frames followed each other.
 */
data class FrameStats(
    val frames: Int,
    val medianMillis: Double,
    val p95Millis: Double,
    val longestMillis: Double,
) {
    val framesPerSecond: Int
        get() = (1_000 / medianMillis).roundToInt()

    companion object {

        /** The limit of SR-DR-01 for the slowest 5% of frames. */
        const val P95_LIMIT_MILLIS = 20.0

        /** Returns null for fewer than two frames. */
        fun of(
            frameTimesNanos: List<Long>,
        ): FrameStats? {
            val intervals = frameTimesNanos.zipWithNext { first, second -> (second - first) / 1_000_000.0 }.sorted()
            if (intervals.isEmpty()) return null

            return FrameStats(
                frames = intervals.size,
                medianMillis = intervals.percentile(0.5),
                p95Millis = intervals.percentile(0.95),
                longestMillis = intervals.last(),
            )
        }
    }
}

/** Expects a sorted, non-empty list. */
internal fun List<Double>.percentile(
    fraction: Double,
): Double = this[(fraction * lastIndex).roundToInt()]
