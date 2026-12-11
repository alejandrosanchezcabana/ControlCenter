package app.threefoldlauncher.wallpaper

import android.os.Bundle

/**
 * The open space on the home screen where nothing is drawn: below the widget row, above the favorites
 * and beside the A-Z rail (left of it, or right of it in right-to-left languages). In window pixels,
 * which are the wallpaper's own pixels, since both fill the screen.
 * The bold designs put their one big shape here, so it never sits behind text (#203).
 */
data class FreeBand(val top: Float, val bottom: Float, val left: Float, val right: Float) {
    val height: Float get() = bottom - top

    /**
     * Where a bold design draws, on a [w]-wide wallpaper: the band less a margin, or null when that
     * leaves too little room for a shape to read (about 96dp on a typical phone), so only the ground shows.
     */
    fun stage(w: Float): Stage? {
        val margin = w * MARGIN
        val stage = Stage(left + margin, top + margin, right - margin, bottom - margin)
        return stage.takeIf { it.height >= w * MIN_HEIGHT && it.width >= w * MIN_HEIGHT }
    }

    fun toBundle(): Bundle = Bundle().apply {
        putFloat(KEY_TOP, top)
        putFloat(KEY_BOTTOM, bottom)
        putFloat(KEY_LEFT, left)
        putFloat(KEY_RIGHT, right)
    }

    companion object {
        /** The `WallpaperManager.sendWallpaperCommand` action the launcher sends and the live wallpaper reads. */
        const val COMMAND = "app.threefoldlauncher.FREE_BAND"

        /** As fractions of the width: about 12dp and 96dp on a 411dp-wide phone. */
        const val MARGIN = .03f
        const val MIN_HEIGHT = .23f

        private const val KEY_TOP = "top"
        private const val KEY_BOTTOM = "bottom"
        private const val KEY_LEFT = "left"
        private const val KEY_RIGHT = "right"

        /** A band with no room, for when the favorites, search or another page cover the screen. */
        val NONE = FreeBand(0f, 0f, 0f, 0f)

        /** Roughly where the band is with a short widget row and a few favorites: used for thumbnails and previews. */
        fun typical(w: Float, h: Float) = FreeBand(top = h * .3f, bottom = h * .6f, left = 0f, right = w * .9f)

        /** The band in a command's extras, or null if they don't hold one. */
        fun from(extras: Bundle?): FreeBand? {
            if (extras == null || listOf(KEY_TOP, KEY_BOTTOM, KEY_LEFT, KEY_RIGHT).any { !extras.containsKey(it) }) return null
            return FreeBand(extras.getFloat(KEY_TOP), extras.getFloat(KEY_BOTTOM), extras.getFloat(KEY_LEFT), extras.getFloat(KEY_RIGHT))
        }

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
