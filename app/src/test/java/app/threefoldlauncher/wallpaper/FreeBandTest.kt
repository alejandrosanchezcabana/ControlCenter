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
        val stage = required(band.stage(w))
        assertTrue(stage.top > band.top && stage.bottom < band.bottom)
        assertTrue(stage.left > band.left && stage.right < band.right)
    }

    @Test
    fun tooShortABandHasNoStage() {
        // 96dp on a 411dp-wide screen is about 23% of the width.
        assertNull(FreeBand(top = 700f, bottom = 700f + w * .2f, left = 0f, right = 980f).stage(w))
        assertNull(FreeBand.NONE.stage(w))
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
        val stage = required(FreeBand.between(widgetsBottom = 700f, favoritesTop = 1400f, left = 100f, right = w).stage(w))
        assertTrue(stage.left > 100f && stage.right < w)
    }

    @Test
    fun typicalBandHasAStage() {
        val stage = required(FreeBand.typical(w, h).stage(w))
        assertTrue(stage.height > 0f && stage.width > 0f)
    }

    @Test
    fun onlyTheNewDesignsAreBold() {
        assertEquals(
            listOf("Signal", "Scope", "Sun", "Meter", "Livery"),
            DesignWallpaper.entries.filter { it.bold }.map { it.name },
        )
    }

    private fun required(stage: Stage?): Stage {
        assertNotNull(stage)
        return stage!!
    }
}
