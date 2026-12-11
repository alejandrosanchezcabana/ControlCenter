package app.threefoldlauncher.wallpaper

import android.graphics.Path

/**
 * Where launcher text sits on any page, for the still designs, which can't be told where it is (#178).
 * In wallpaper pixels, on a [w] × [h] wallpaper with `dp` pixels per dp, for a left-to-right layout with the
 * A-Z rail on the right.
 *
 * - **Text column:** from the 24dp side padding to the rail, between the clock and the search field. The
 *   favorites, the scene line and the scrolled app list all live here.
 * - **Search band:** the search field across the bottom.
 *
 * Inside them, line art fades to [FADE] of its alpha, and accents stay out entirely. The left margin, the top
 * (the clock) and the rail are outside them, but the top and the rail have rules of their own (DESIGN.md).
 */
object ContentZones {
    /** Line art inside a zone keeps this share of its alpha. */
    const val FADE = .4f

    /** The text column's left edge: the 24dp side padding. */
    const val TEXT_START_DP = 24f

    /** The A-Z rail's width. */
    const val RAIL_DP = 28f

    /** Inset of the search field from the screen edges. */
    const val SEARCH_INSET_DP = 16f

    const val COLUMN_TOP = .12f
    const val SEARCH_TOP = .88f
    const val SEARCH_BOTTOM = .97f

    fun zones(w: Float, h: Float, dp: Float): List<Stage> = listOf(
        Stage(TEXT_START_DP * dp, h * COLUMN_TOP, w - RAIL_DP * dp, h * SEARCH_TOP),
        Stage(SEARCH_INSET_DP * dp, h * SEARCH_TOP, w - SEARCH_INSET_DP * dp, h * SEARCH_BOTTOM),
    )

    fun path(w: Float, h: Float, dp: Float): Path = Path().apply {
        zones(w, h, dp).forEach { addRect(it.left, it.top, it.right, it.bottom, Path.Direction.CW) }
    }
}

/** Whether this rectangle and [other] overlap by more than an edge. */
fun Stage.intersects(other: Stage): Boolean =
    left < other.right && other.left < right && top < other.bottom && other.top < bottom
