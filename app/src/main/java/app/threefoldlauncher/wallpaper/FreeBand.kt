package app.threefoldlauncher.wallpaper

import android.os.Bundle
import kotlin.math.min

/**
 * The open space on the home screen where nothing is drawn: below the widget row, above the favorites
 * and beside the A-Z rail (left of it, or right of it in right-to-left languages). In window pixels,
 * which are the wallpaper's own pixels, since both fill the screen.
 * The bold designs put their one big shape here, so it never sits behind text (#203).
 */
data class FreeBand(val top: Float, val bottom: Float, val left: Float, val right: Float) {
    val height: Float get() = bottom - top

    /**
     * Where a bold design draws, on a [w] × [h] wallpaper: the band less a margin, or null when that
     * leaves too little room for a shape to read (about 96dp on a typical phone), so only the ground shows.
     * Both are fractions of the short side, so they stay the same size when the phone turns.
     */
    fun stage(w: Float, h: Float): Stage? {
        val side = min(w, h)
        val margin = side * MARGIN
        val stage = Stage(left + margin, top + margin, right - margin, bottom - margin)
        return stage.takeIf { it.height >= side * MIN_SIDE && it.width >= side * MIN_SIDE }
    }

    /** Whether the band lies on a [w] × [h] wallpaper; one sent before the screen turned may not. */
    fun fits(w: Float, h: Float): Boolean = left >= 0f && top >= 0f && right <= w && bottom <= h

    fun toBundle(): Bundle = Bundle().apply {
        putFloat(KEY_TOP, top)
        putFloat(KEY_BOTTOM, bottom)
        putFloat(KEY_LEFT, left)
        putFloat(KEY_RIGHT, right)
    }

    companion object {
        /** The `WallpaperManager.sendWallpaperCommand` action the launcher sends and the live wallpaper reads. */
        const val COMMAND = "app.threefoldlauncher.FREE_BAND"

        /** The stage's inset from the band, as a fraction of the short side: about 12dp on a 411dp-wide phone. */
        const val MARGIN = .03f

        /** The smallest stage, in both height and width, as a fraction of the short side: about 96dp. */
        const val MIN_SIDE = .23f

        private const val KEY_TOP = "top"
        private const val KEY_BOTTOM = "bottom"
        private const val KEY_LEFT = "left"
        private const val KEY_RIGHT = "right"

        /** A band with no room, for when the favorites, search or another page cover the screen. */
        val NONE = FreeBand(0f, 0f, 0f, 0f)

        /**
         * Roughly where the band is with a short widget row and a few favorites, beside a rail on the right,
         * or on the left when [rtl]: used for thumbnails and previews, and until the launcher sends one.
         */
        fun typical(w: Float, h: Float, rtl: Boolean = false) =
            if (rtl) FreeBand(top = h * .3f, bottom = h * .6f, left = w * .1f, right = w)
            else FreeBand(top = h * .3f, bottom = h * .6f, left = 0f, right = w * .9f)

        /** The band in a command's extras, or null if they don't hold one. */
        fun from(extras: Bundle?): FreeBand? {
            if (extras == null || listOf(KEY_TOP, KEY_BOTTOM, KEY_LEFT, KEY_RIGHT).any { !extras.containsKey(it) }) return null
            return FreeBand(extras.getFloat(KEY_TOP), extras.getFloat(KEY_BOTTOM), extras.getFloat(KEY_LEFT), extras.getFloat(KEY_RIGHT))
        }

        /**
         * The band the home screen sends now, or null to hold the last one.
         * - **Held** while the pager is [scrolling] (the page's edges move with the finger) or [loading]
         *   (the empty column would read as all free), and off the main page: the wallpaper stays the same
         *   behind every page, so swiping to News or Widgets and back doesn't make the shape vanish and return.
         * - **None** on the main page with the app list, search or a tag open ([resting] is false).
         */
        fun forHome(
            scrolling: Boolean,
            loading: Boolean,
            onMainPage: Boolean,
            resting: Boolean,
            widgetsBottom: Float,
            favoritesTop: Float,
            left: Float,
            right: Float,
        ): FreeBand? = when {
            scrolling || loading || !onMainPage -> null
            resting -> between(widgetsBottom, favoritesTop, left, right)
            else -> NONE
        }

        /**
         * Where the favorites start, in window pixels: the first row's offset in a list that stacks its rows
         * at the bottom, or the list's end when it has none. A scrolled list gives its top or above.
         */
        fun favoritesTop(viewportTop: Float, firstRowOffset: Int?, viewportEnd: Int): Float =
            viewportTop + (firstRowOffset ?: viewportEnd)

        /**
         * The band between [widgetsBottom] and [favoritesTop], across the favorites column from [left] to
         * [right] (everything but the rail), or [NONE] when the favorites reach up to the widgets.
         * All in window pixels.
         */
        fun between(widgetsBottom: Float, favoritesTop: Float, left: Float, right: Float): FreeBand =
            if (favoritesTop <= widgetsBottom || right <= left) NONE else FreeBand(widgetsBottom, favoritesTop, left, right)
    }
}

/** A rectangle, in wallpaper pixels. Plain floats, so the layout can be tested without Android. */
data class Stage(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2
}
