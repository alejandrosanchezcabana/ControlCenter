package app.threefoldlauncher.wallpaper

import android.graphics.Path
import kotlin.math.min

/**
 * Where launcher text sits on any page, for the still designs, which can't be told where it is (#178).
 * In wallpaper pixels, on a [w] × [h] wallpaper, for a left-to-right layout with the A-Z rail on the right.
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

    /** The text column's left edge, as a share of the short side: 24dp on a 411dp-wide phone is about 5.8%. */
    const val TEXT_START = .055f

    /** The A-Z rail's width, as a share of the short side. */
    const val RAIL = .1f

    /** Inset of the search field from the screen edges: 16dp ≈ 4% of the short side. */
    const val SEARCH_INSET = .04f

    const val COLUMN_TOP = .12f
    const val SEARCH_TOP = .88f
    const val SEARCH_BOTTOM = .97f

    fun zones(w: Float, h: Float): List<Stage> {
        val side = min(w, h)
        return listOf(
            Stage(side * TEXT_START, h * COLUMN_TOP, w - side * RAIL, h * SEARCH_TOP),
            Stage(side * SEARCH_INSET, h * SEARCH_TOP, w - side * SEARCH_INSET, h * SEARCH_BOTTOM),
        )
    }

    fun path(w: Float, h: Float): Path = Path().apply {
        zones(w, h).forEach { addRect(it.left, it.top, it.right, it.bottom, Path.Direction.CW) }
    }
}

/** Whether this rectangle and [other] overlap by more than an edge. */
fun Stage.intersects(other: Stage): Boolean =
    left < other.right && other.left < right && top < other.bottom && other.top < bottom
