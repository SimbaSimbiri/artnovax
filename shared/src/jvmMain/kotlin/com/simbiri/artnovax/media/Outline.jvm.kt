package com.simbiri.artnovax.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal actual fun pictureOf(
    pixels: Pixels,
): ImageBitmap = pixels.toImage().toComposeImageBitmap()

internal actual fun pngOf(
    pixels: Pixels,
): ByteArray = checkNotNull(pixels.toImage().encodeToData(EncodedImageFormat.PNG)).bytes

private fun Pixels.toImage(): Image {
    val bytes = ByteBuffer.allocate(colors.size * Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(colors)
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    return Image.makeRaster(info, bytes.array(), width * Int.SIZE_BYTES)
}
