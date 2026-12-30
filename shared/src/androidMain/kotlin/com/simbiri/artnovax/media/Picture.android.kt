package com.simbiri.artnovax.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

internal actual fun preparePicture(
    bytes: ByteArray,
): ByteArray? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    val longest = max(size.outWidth, size.outHeight)
    if (longest <= 0) return null

    // Large photos would not fit into memory.
    var sample = 1
    while (longest / (sample * 2) >= MAX_PICTURE_SIDE) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

    val turn = turnOf(bytes)
    val scale = (MAX_PICTURE_SIDE / max(picture.width, picture.height).toFloat()).coerceAtMost(1f)
    val width = (picture.width * scale).roundToInt().coerceAtLeast(1)
    val height = (picture.height * scale).roundToInt().coerceAtLeast(1)
    val isSideways = turn % 180 != 0
    val result = Bitmap.createBitmap(
        if (isSideways) height else width, if (isSideways) width else height, Bitmap.Config.ARGB_8888,
    )
    val matrix = Matrix().apply {
        postScale(width / picture.width.toFloat(), height / picture.height.toFloat())
        postTranslate(-width / 2f, -height / 2f)
        postRotate(turn.toFloat())
        postTranslate(result.width / 2f, result.height / 2f)
    }
    Canvas(result).apply {
        // JPEG knows no transparency.
        drawColor(Color.WHITE)
        drawBitmap(picture, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    }
    return ByteArrayOutputStream().also { result.compress(Bitmap.CompressFormat.JPEG, PICTURE_QUALITY, it) }.toByteArray()
}

/** Cameras save photos as they held the phone and only note how to turn them. */
private fun turnOf(
    bytes: ByteArray,
): Int = try {
    when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }
} catch (_: IOException) {
    0
}
