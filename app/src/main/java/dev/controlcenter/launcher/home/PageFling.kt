package dev.controlcenter.launcher.home

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Where the page pager settles after a swipe, from where it was let go and how fast. */
object PageSettle {

    /**
     * [position] is the fractional page (current page plus its offset). [velocity] is in pages'
     * order: positive moves toward later pages. A fling at least [minFlingVelocity] fast goes
     * on to the next page in its direction; a slower release settles on the nearest page.
     */
    fun target(position: Float, velocity: Float, minFlingVelocity: Float, pageCount: Int): Int {
        val page = when {
            velocity >= minFlingVelocity -> ceil(position).toInt()
            velocity <= -minFlingVelocity -> floor(position).toInt()
            else -> position.roundToInt()
        }
        return page.coerceIn(0, pageCount - 1)
    }
}

/**
 * The page pager's connection to scrolling content inside its pages, [default] in every way but
 * one. A swipe that starts on a widget stack is dragged by the stack's own pager, which hands the
 * page pager the movement but not the fling: by default the page pager drops a page's fling. So
 * a quick, short swipe from the Widgets page moved the page a little and then sprang back. Here,
 * when such a swipe has moved the page, the page settles using that fling.
 */
class ChildFlingSettlesPage(
    private val state: PagerState,
    private val default: NestedScrollConnection,
    private val minFlingVelocity: Float,
    private val rtl: Boolean,
) : NestedScrollConnection by default {

    override suspend fun onPreFling(available: Velocity): Velocity {
        val offset = state.currentPageOffsetFraction
        if (abs(offset) < MOVED) return default.onPreFling(available)
        // Nested scroll velocity follows the finger. Later pages sit to the right, so a finger
        // moving left goes to them; right-to-left layouts mirror the pages, and so the sign.
        val target = PageSettle.target(
            position = state.currentPage + offset,
            velocity = if (rtl) available.x else -available.x,
            minFlingVelocity = minFlingVelocity,
            pageCount = state.pageCount,
        )
        state.animateScrollToPage(target)
        return Velocity(available.x, 0f)
    }

    private companion object {
        const val MOVED = 0.001f
    }
}
