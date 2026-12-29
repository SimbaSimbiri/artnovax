package com.simbiri.artnovax.drawingtest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.IntSize
import com.simbiri.artnovax.drawing.DrawingState
import com.simbiri.artnovax.drawing.DrawingTool
import kotlinx.coroutines.channels.Channel
import kotlin.math.roundToInt
import kotlin.time.measureTime

/**
 * Measures drawing by hand and with [StandardDrawing].
 */
internal class DrawingTestRecorder(
    private val state: DrawingState,
) {
    var handResult by mutableStateOf<String?>(null)
        private set
    var standardResult by mutableStateOf<String?>(null)
        private set
    var isRunning by mutableStateOf(false)
        private set

    private val handFrames = mutableListOf<Long>()
    private val pointAges = mutableListOf<Double>()
    private var points = 0
    private var pressures = Float.MAX_VALUE..0f
    private var lastInputMillis: Long? = null
    private var inputType: PointerType = PointerType.Unknown
    private val inputArrived = Channel<Unit>(Channel.CONFLATED)

    fun onInput(
        change: PointerInputChange,
    ) {
        if (isRunning) return
        points += change.historical.size + 1
        pressures = minOf(pressures.start, change.pressure)..maxOf(pressures.endInclusive, change.pressure)
        lastInputMillis = change.uptimeMillis
        inputType = change.type
        inputArrived.trySend(Unit)
    }

    /**
     * Runs until cancelled. Asks for frames only while the user draws, so
     * that an idle screen uses no power.
     */
    suspend fun watchHandDrawing() {
        while (true) {
            inputArrived.receive()

            var isDrawing = !isRunning
            while (isDrawing) {
                withFrameNanos { frameTime -> isDrawing = recordFrame(frameTime) }
            }
            summarizeHandDrawing()
        }
    }

    /** Returns false once the user has paused. */
    private fun recordFrame(
        frameTime: Long,
    ): Boolean {
        val input = lastInputMillis

        if (input != null) {
            inputClockMillis()?.let { now -> pointAges += (now - input).toDouble() }
            lastInputMillis = null
            handFrames += frameTime
        }
        val lastFrame = handFrames.lastOrNull() ?: return false
        return frameTime - lastFrame < PAUSE_NANOS
    }

    private fun summarizeHandDrawing() {
        if (handFrames.isEmpty()) return
        val seconds = (handFrames.last() - handFrames.first()) / 1e9
        val stats = FrameStats.of(handFrames)

        if (stats != null && seconds >= MIN_HAND_SECONDS) {
            handResult = buildString {
                append("By hand with ${inputType.label()}: ")
                append("${(points / seconds).roundToInt()} points per second, ")
                append("pressure ${pressures.start.oneDecimal()} to ${pressures.endInclusive.oneDecimal()}, ")
                append("updates every ${stats.medianMillis.oneDecimal()} ms (95%: ${stats.p95Millis.oneDecimal()} ms)")
                if (pointAges.isNotEmpty()) {
                    append(", newest point ${pointAges.sorted().percentile(0.5).oneDecimal()} ms old when drawn")
                }
            }
        }
        handFrames.clear()
        pointAges.clear()
        points = 0
        pressures = Float.MAX_VALUE..0f
    }

    suspend fun runStandardTest(
        size: IntSize,
    ) {
        if (isRunning || size == IntSize.Zero) return
        isRunning = true

        try {
            state.clear()
            val before = Triple(state.tool, state.color, state.width)
            val frames = drawStandardDrawing(size)
            val undoMillis = measureTime { repeat(UNDO_COUNT) { state.undo() } }.inWholeMicroseconds / 1_000.0 / UNDO_COUNT
            repeat(UNDO_COUNT) { state.redo() }
            state.tool = before.first
            state.color = before.second
            state.width = before.third

            FrameStats.of(frames)?.let { stats -> standardResult = describe(stats, undoMillis, size) }
        } finally {
            state.finish()
            isRunning = false
        }
    }

    private suspend fun drawStandardDrawing(
        size: IntSize,
    ): List<Long> {
        val frames = mutableListOf<Long>()
        val start = withFrameNanos { it }
        var drawn = 0
        val total = StandardDrawing.STROKES * StandardDrawing.POINTS_PER_STROKE

        while (drawn < total) {
            withFrameNanos { now ->
                frames += now
                // Slow devices get the points they are behind with, as from a real pen.
                val due = ((now - start) / 1e6 / StandardDrawing.STROKE_MILLIS * StandardDrawing.POINTS_PER_STROKE)
                    .toInt().coerceAtMost(total)

                while (drawn < due) {
                    val stroke = drawn / StandardDrawing.POINTS_PER_STROKE
                    val index = drawn % StandardDrawing.POINTS_PER_STROKE
                    val point = StandardDrawing.pointFor(stroke, index, size)

                    if (index == 0) {
                        state.tool = StandardDrawing.toolFor(stroke)
                        state.color = StandardDrawing.colorFor(stroke)
                        state.width = if (state.tool == DrawingTool.PENCIL) size.width / 100f else size.width / 25f
                        state.start(point)
                    } else {
                        state.extend(point)
                    }
                    if (index == StandardDrawing.POINTS_PER_STROKE - 1) state.finish()
                    drawn++
                }
            }
        }
        return frames
    }

    private fun describe(
        stats: FrameStats,
        undoMillis: Double,
        size: IntSize,
    ): String {
        val verdict = if (stats.p95Millis <= FrameStats.P95_LIMIT_MILLIS) "PASS" else "TOO SLOW"

        return """
            $verdict: 95% of frames within ${stats.p95Millis.oneDecimal()} ms (limit ${FrameStats.P95_LIMIT_MILLIS.toInt()} ms)
            ${stats.framesPerSecond} frames per second, longest frame ${stats.longestMillis.oneDecimal()} ms, ${stats.frames} frames
            Undo ${undoMillis.oneDecimal()} ms with ${StandardDrawing.STROKES} strokes, canvas ${size.width} x ${size.height}
            ${deviceName()}
        """.trimIndent()
    }

    private companion object {
        const val PAUSE_NANOS = 300_000_000L
        const val MIN_HAND_SECONDS = 0.5
        const val UNDO_COUNT = 10
    }
}

private fun PointerType.label(): String = when (this) {
    PointerType.Stylus -> "a stylus"
    PointerType.Touch -> "a finger"
    PointerType.Mouse -> "a mouse"
    PointerType.Eraser -> "a stylus eraser"
    else -> "an unknown device"
}

private fun Number.oneDecimal(): String = ((toDouble() * 10).roundToInt() / 10.0).toString()
