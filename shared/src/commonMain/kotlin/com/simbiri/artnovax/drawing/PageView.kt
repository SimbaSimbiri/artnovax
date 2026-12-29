package com.simbiri.artnovax.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

/** Where a position on the page appears on the screen. */
internal data class PageTransform(
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
) {
    fun toPage(position: Offset): Offset = (position - offset) / scale

    fun toView(position: Offset): Offset = position * scale + offset
}

/**
 * Fits a page into the space on the screen, and lets the user look closer.
 *
 * The page keeps its size when the screen turns or the window changes, so no
 * part of a drawing can get lost outside of it.
 */
internal class PageView {
    var page = Size.Zero
        private set
    var view = Size.Zero
        private set
    var transform = PageTransform()
        private set

    /** 1 shows the whole page. */
    var zoom = 1f
        private set

    fun changeView(size: Size) {
        view = size
        showAll()
    }

    fun changePage(size: Size) {
        page = size
        showAll()
    }

    fun showAll() {
        zoom = 1f
        moveTo(fittingScale(), Offset.Zero)
    }

    /**
     * Changes the zoom so that the place under [center] stays there, and
     * then moves the page by [pan].
     */
    fun zoomBy(
        factor: Float,
        center: Offset,
        pan: Offset = Offset.Zero,
    ) {
        val before = transform
        zoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val scale = fittingScale() * zoom
        moveTo(scale, center - (center - before.offset) * (scale / before.scale) + pan)
    }

    /** Centres a page that is smaller than the view, and leaves no gap otherwise. */
    private fun moveTo(
        scale: Float,
        wanted: Offset,
    ) {
        fun limited(wanted: Float, page: Float, view: Float) =
            if (page * scale <= view) (view - page * scale) / 2 else wanted.coerceIn(view - page * scale, 0f)

        transform = PageTransform(
            scale = scale,
            offset = Offset(limited(wanted.x, page.width, view.width), limited(wanted.y, page.height, view.height)),
        )
    }

    private fun fittingScale(): Float =
        if (page.isEmpty() || view.isEmpty()) 1f else minOf(view.width / page.width, view.height / page.height)

    private companion object {
        const val MAX_ZOOM = 8f
    }
}
