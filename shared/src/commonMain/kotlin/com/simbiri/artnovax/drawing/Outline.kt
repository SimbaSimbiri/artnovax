package com.simbiri.artnovax.drawing

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round

/**
 * Lines that the user paints in. They lie above the paint, so they never get
 * lost, and no eraser removes them. Everything between the lines has to be
 * transparent.
 */
class Outline(
    val picture: ImageBitmap,
    /** For people who cannot see it. */
    val description: String?,
) {
    /** In the middle of the [page], as large as possible with some room around it. */
    internal fun areaOn(
        page: Rect,
    ): Rect {
        val scale = minOf(page.width / picture.width, page.height / picture.height) * SHARE
        val size = Size(picture.width * scale, picture.height * scale)
        val left = page.left + (page.width - size.width) / 2
        val top = page.top + (page.height - size.height) / 2
        return Rect(left, top, left + size.width, top + size.height)
    }

    internal fun draw(
        scope: DrawScope,
        page: Rect,
    ) {
        val area = areaOn(page)
        if (area.isEmpty) return
        scope.drawImage(
            image = picture,
            dstOffset = area.topLeft.round(),
            dstSize = IntSize(area.width.toInt().coerceAtLeast(1), area.height.toInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium,
        )
    }

    private companion object {
        const val SHARE = 0.94f
    }
}
