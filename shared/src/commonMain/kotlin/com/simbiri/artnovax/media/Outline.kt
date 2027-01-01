package com.simbiri.artnovax.media

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A picture as numbers, each with alpha, red, green and blue. */
internal class Pixels(
    val width: Int,
    val height: Int,
    val colors: IntArray,
)

internal expect fun pictureOf(pixels: Pixels): ImageBitmap

/** Without any loss, because lines get blurred in a JPEG. */
internal expect fun pngOf(pixels: Pixels): ByteArray

/** Makes the picture smaller if necessary. */
internal fun readPixels(
    bytes: ByteArray,
    maxSide: Int = MAX_OUTLINE_SIDE,
): Pixels {
    val original = bytes.decodeToImageBitmap()
    val scale = (maxSide / maxOf(original.width, original.height).toFloat()).coerceAtMost(1f)
    val width = (original.width * scale).roundToInt().coerceAtLeast(1)
    val height = (original.height * scale).roundToInt().coerceAtLeast(1)
    val picture = if (scale == 1f) {
        original
    } else {
        ImageBitmap(width, height).also {
            Canvas(it).drawImageRect(
                original, IntOffset.Zero, IntSize(original.width, original.height), IntOffset.Zero, IntSize(width, height),
                Paint().apply { filterQuality = FilterQuality.Medium },
            )
        }
    }
    return Pixels(width, height, IntArray(width * height).also { picture.readPixels(it) })
}

/**
 * Draws the contours of a photo or a painting as dark lines on white. Lines
 * of a drawing stay lines.
 *
 * Something is a line when it is darker than what surrounds it. [detail] from
 * 0 to 1 decides how large and how clear it has to be.
 */
internal fun outlineOf(
    picture: Pixels,
    detail: Float,
): Pixels {
    val width = picture.width
    val height = picture.height
    val finest = maxOf(width, height) / 1_000f
    val size = finest * (COARSE + (FINE - COARSE) * detail)
    val clearest = CLEAR_LIMIT + (FAINT_LIMIT - CLEAR_LIMIT) * detail
    val ink = FloatArray(picture.colors.size)

    // Red on green can be equally bright, so every colour is compared.
    for (shift in intArrayOf(16, 8, 0)) {
        val light = FloatArray(ink.size) { (picture.colors[it] shr shift and 0xFF) / 255f }
        val near = blurred(light, width, height, size)
        val around = blurred(light, width, height, size * 1.6f)
        for (index in ink.indices) ink[index] = maxOf(ink[index], (around[index] - near[index]) / clearest - 0.5f)
    }
    for (index in ink.indices) ink[index] = ink[index].coerceAtMost(1f)
    removeSpecks(ink, width, height, smallest = (finest * finest * SPECK * (1.6f - detail)).roundToInt())

    return Pixels(width, height, IntArray(ink.size) { index ->
        fun mix(line: Int) = (255 - (255 - line) * ink[index]).roundToInt()
        (0xFF shl 24) or (mix(LINE_RED) shl 16) or (mix(LINE_GREEN) shl 8) or mix(LINE_BLUE)
    })
}

/** Keeps the lines of an outline and makes the paper between them transparent. */
internal fun linesOf(
    outline: Pixels,
): Pixels = Pixels(outline.width, outline.height, IntArray(outline.colors.size) { index ->
    val dark = 1 - brightnessOf(outline.colors[index])
    val alpha = (dark / (1 - brightnessOf(LINE)) * 255).roundToInt().coerceIn(0, 255)
    (alpha shl 24) or (LINE and 0xFFFFFF)
})

private fun brightnessOf(color: Int): Float =
    ((color shr 16 and 0xFF) * 0.299f + (color shr 8 and 0xFF) * 0.587f + (color and 0xFF) * 0.114f) / 255

/** Three simple blurs come very close to a round one, whatever its [size]. */
private fun blurred(
    values: FloatArray,
    width: Int,
    height: Int,
    size: Float,
): FloatArray {
    // With whole numbers, small sizes would hardly differ from each other.
    val radius = (sqrt(4 * size * size + 1) - 1) / 2
    var from = values
    repeat(3) {
        val across = FloatArray(values.size)
        for (y in 0 until height) blurLine(from, across, y * width, 1, width, radius)
        val down = FloatArray(values.size)
        for (x in 0 until width) blurLine(across, down, x, width, height, radius)
        from = down
    }
    return from
}

/** Averages [radius] values on both sides. A part of a value counts for the rest of the radius. */
private fun blurLine(
    from: FloatArray,
    to: FloatArray,
    start: Int,
    step: Int,
    count: Int,
    radius: Float,
) {
    val whole = radius.toInt()
    val part = radius - whole
    fun at(index: Int) = from[start + index.coerceIn(0, count - 1) * step]

    var sum = 0f
    for (index in -whole..whole) sum += at(index)
    for (index in 0 until count) {
        val edges = at(index - whole - 1) + at(index + whole + 1)
        to[start + index * step] = (sum + edges * part) / (2 * radius + 1)
        sum += at(index + whole + 1) - at(index - whole)
    }
}

/** Dust and the grain of paper would only disturb. */
private fun removeSpecks(
    ink: FloatArray,
    width: Int,
    height: Int,
    smallest: Int,
) {
    val isKnown = BooleanArray(ink.size)
    val spot = IntArray(ink.size)

    for (first in ink.indices) {
        if (isKnown[first] || ink[first] <= 0f) continue
        var count = 0
        var next = 0
        var strength = 0f
        spot[count++] = first
        isKnown[first] = true
        while (next < count) {
            val index = spot[next++]
            strength += ink[index]
            val x = index % width
            val y = index / width
            for (nearY in maxOf(y - 1, 0)..minOf(y + 1, height - 1)) {
                for (nearX in maxOf(x - 1, 0)..minOf(x + 1, width - 1)) {
                    val near = nearY * width + nearX
                    if (!isKnown[near] && ink[near] > 0f) {
                        isKnown[near] = true
                        spot[count++] = near
                    }
                }
            }
        }
        if (strength < smallest) for (index in 0 until count) ink[spot[index]] = 0f
    }
}

private const val MAX_OUTLINE_SIDE = 1_400
private const val LINE_RED = 0x2A
private const val LINE_GREEN = 0x1B
private const val LINE_BLUE = 0x1C
private const val LINE = (LINE_RED shl 16) or (LINE_GREEN shl 8) or LINE_BLUE
private const val COARSE = 3.5f
private const val FINE = 1.1f
private const val CLEAR_LIMIT = 0.045f
private const val FAINT_LIMIT = 0.018f
private const val SPECK = 60f
