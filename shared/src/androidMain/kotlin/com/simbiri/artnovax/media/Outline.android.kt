package com.simbiri.artnovax.media

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

internal actual fun pictureOf(
    pixels: Pixels,
): ImageBitmap = pixels.toBitmap().asImageBitmap()

internal actual fun pngOf(
    pixels: Pixels,
): ByteArray = ByteArrayOutputStream()
    .also { pixels.toBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    .toByteArray()

private fun Pixels.toBitmap(): Bitmap = Bitmap.createBitmap(colors, width, height, Bitmap.Config.ARGB_8888)
