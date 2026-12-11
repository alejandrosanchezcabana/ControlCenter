package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeBandTest {
    private val w = 1080f
    private val h = 2400f

    @Test
    fun stageStaysInsideTheBand() {
        val band = FreeBand(top = 700f, bottom = 1400f, left = 0f, right = 980f)
        val stage = required(band.stage(w, h))
        assertTrue(stage.top > band.top && stage.bottom < band.bottom)
        assertTrue(stage.left > band.left && stage.right < band.right)
    }

    @Test
    fun tooShortABandHasNoStage() {
        // 96dp on a 411dp-wide screen is about 23% of the width.
        assertNull(FreeBand(top = 700f, bottom = 700f + w * .2f, left = 0f, right = 980f).stage(w, h))
        assertNull(FreeBand.NONE.stage(w, h))
    }

    @Test
    fun favoritesReachingTheWidgetsLeaveNoBand() {
        assertEquals(FreeBand.NONE, FreeBand.between(widgetsBottom = 900f, favoritesTop = 850f, left = 0f, right = 980f))
        assertEquals(FreeBand(900f, 1500f, 0f, 980f), FreeBand.between(widgetsBottom = 900f, favoritesTop = 1500f, left = 0f, right = 980f))
    }

    @Test
    fun aColumnWithNoWidthMeansNoBand() {
        assertEquals(FreeBand.NONE, FreeBand.between(widgetsBottom = 900f, favoritesTop = 1500f, left = 500f, right = 500f))
    }

    @Test
    fun rightToLeftPutsTheStageRightOfTheRail() {
        // The rail on the left, as in Arabic or Hebrew: the column runs from its edge to the screen's.
        val stage = required(FreeBand.between(widgetsBottom = 700f, favoritesTop = 1400f, left = 100f, right = w).stage(w, h))
        assertTrue(stage.left > 100f && stage.right < w)
    }

    @Test
    fun typicalBandHasAStage() {
        val stage = required(FreeBand.typical(w, h).stage(w, h))
        assertTrue(stage.height > 0f && stage.width > 0f)
    }

    @Test
    fun onlyTheNewDesignsAreBold() {
        assertEquals(
            listOf("Signal", "Scope", "Sun", "Meter", "Livery"),
            DesignWallpaper.entries.filter { it.bold }.map { it.name },
        )
    }

    @Test
    fun typicalBandMirrorsForRightToLeft() {
        val ltr = FreeBand.typical(w, h)
        val rtl = FreeBand.typical(w, h, rtl = true)
        assertEquals(w - ltr.right, rtl.left, 0f)
        assertEquals(w, rtl.right, 0f)
    }

    @Test
    fun marginsFollowTheShortSide() {
        // Turned sideways, the same band keeps the same stage.
        val band = FreeBand(top = 100f, bottom = 900f, left = 0f, right = 1800f)
        assertEquals(band.stage(w, h), band.stage(h, w))
    }

    @Test
    fun aBandFromBeforeTheScreenTurnedDoesNotFit() {
        val portrait = FreeBand(top = 700f, bottom = 1400f, left = 0f, right = 980f)
        assertTrue(portrait.fits(w, h))
        assertTrue(!portrait.fits(h, w))
    }

    @Test
    fun favoritesStartAtTheFirstRowOrTheListEnd() {
        assertEquals(1700f, FreeBand.favoritesTop(viewportTop = 500f, firstRowOffset = 1200, viewportEnd = 1500), 0f)
        // No rows (only the hint or nothing yet): the list's end.
        assertEquals(2000f, FreeBand.favoritesTop(viewportTop = 500f, firstRowOffset = null, viewportEnd = 1500), 0f)
        // Scrolled: the first row starts above the list, so the favorites reach the widgets.
        assertEquals(FreeBand.NONE, FreeBand.between(900f, FreeBand.favoritesTop(500f, -40, 1500), 0f, 980f))
    }

    @Test
    fun homeHoldsTheBandWhileScrollingOrLoading() {
        assertNull(home(scrolling = true))
        assertNull(home(loading = true))
        assertNull(home(scrolling = true, onMainPage = false))
    }

    /** Regression: swiping to News and back made a bold design's shape vanish and pop back. */
    @Test
    fun homeHoldsTheBandOffTheMainPage() {
        assertNull(home(onMainPage = false))
        assertNull(home(onMainPage = false, resting = false))
    }

    @Test
    fun homeSendsNoBandWhenNotResting() {
        assertEquals(FreeBand.NONE, home(resting = false))
    }

    @Test
    fun homeSendsTheBandAtRestOnTheMainPage() {
        assertEquals(FreeBand(700f, 1400f, 0f, 980f), home())
    }

    private fun home(
        scrolling: Boolean = false,
        loading: Boolean = false,
        onMainPage: Boolean = true,
        resting: Boolean = true,
    ) = FreeBand.forHome(scrolling, loading, onMainPage, resting, widgetsBottom = 700f, favoritesTop = 1400f, left = 0f, right = 980f)

    private fun required(stage: Stage?): Stage {
        assertNotNull(stage)
        return stage!!
    }
}
