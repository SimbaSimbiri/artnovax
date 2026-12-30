package com.simbiri.artnovax.media

import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

internal actual fun preparePicture(
    bytes: ByteArray,
): ByteArray? {
    val picture = try {
        // Also turns photos the right way.
        Image.makeFromEncoded(bytes)
    } catch (_: IllegalArgumentException) {
        return null
    }
    val scale = (MAX_PICTURE_SIDE / maxOf(picture.width, picture.height).toFloat()).coerceAtMost(1f)
    val width = (picture.width * scale).roundToInt().coerceAtLeast(1)
    val height = (picture.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)

    // JPEG knows no transparency.
    surface.canvas.clear(Color.WHITE)
    surface.canvas.drawImageRect(
        picture, Rect.makeWH(picture.width.toFloat(), picture.height.toFloat()),
        Rect.makeWH(width.toFloat(), height.toFloat()), SamplingMode.MITCHELL, null, true,
    )
    return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, PICTURE_QUALITY)?.bytes
}
