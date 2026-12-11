package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperBandsTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF101010.toInt()

    /** A 54-pixel-wide copy of a 411dp-wide screen. */
    private val DP = 54f / 411

    /** A [w] × [h] picture: [top] above [split] (a fraction of the height), [bottom] below. */
    private fun picture(w: Int, h: Int, split: Float, top: Int, bottom: Int) =
        IntArray(w * h) { if (it / w < h * split) top else bottom }

    /** Regression for #177: Android's default wallpaper, white at the top and near-black at the bottom. */
    @Test
    fun splitWallpaperGivesDarkInkAboveAndLightInkBelow() {
        val bands = WallpaperBands.measure(picture(54, 120, .5f, white, black), 54, 120, DP)
        assertTrue("header on white", bands.darkInk(0f, .2f))
        assertFalse("list row on black", bands.darkInk(.7f, .75f))
        assertFalse("search on black", bands.darkInk(.9f, .96f))
    }

    @Test
    fun aStretchCrossingTheSplitPicksTheInkThatStaysReadable() {
        // Mostly black with a little white: light ink's worst case is the white, dark ink's the black.
        val bands = WallpaperBands.measure(picture(54, 120, .5f, white, black), 54, 120, DP)
        // Either way one part fails; the pick must be the one with the higher worst-case contrast.
        val dark = bands.darkInk(.45f, .55f)
        val darkWorst = WallpaperBands.contrast(WallpaperBands.DARK_INK, WallpaperBands.luminance(black))
        val lightWorst = WallpaperBands.contrast(WallpaperBands.LIGHT_INK, WallpaperBands.luminance(white))
        assertTrue(dark == darkWorst > lightWorst)
    }

    @Test
    fun marginMarksDontCount() {
        // A black stripe in the left margin only, on white: still dark ink.
        val w = 54
        val h = 120
        val pixels = IntArray(w * h) { if (it % w < 3) black else white }
        assertTrue(WallpaperBands.measure(pixels, w, h, DP).darkInk(0f, 1f))
    }

    @Test
    fun rightToLeftLeavesOutTheRightMarginInstead() {
        // A black stripe in the right margin, on white: counted left to right, left out right to left.
        val w = 54
        val h = 120
        val pixels = IntArray(w * h) { if (it % w >= w - 3) black else white }
        assertFalse(WallpaperBands.measure(pixels, w, h, DP).darkInk(0f, 1f))
        assertTrue(WallpaperBands.measure(pixels, w, h, DP, rtl = true).darkInk(0f, 1f))
    }

    @Test
    fun uniformInkOnlyWhenEveryBandAgrees() {
        assertEquals(true, WallpaperBands.measure(IntArray(54 * 120) { white }, 54, 120, DP).uniformDarkInk)
        assertEquals(false, WallpaperBands.measure(IntArray(54 * 120) { black }, 54, 120, DP).uniformDarkInk)
        assertNull(WallpaperBands.measure(picture(54, 120, .5f, white, black), 54, 120, DP).uniformDarkInk)
    }

    @Test
    fun encodeRoundTrips() {
        val bands = WallpaperBands.measure(picture(54, 120, .3f, white, black), 54, 120, DP)
        val back = WallpaperBands.decode(bands.encode())!!
        assertArrayEquals(bands.min, back.min, 1e-4f)
        assertArrayEquals(bands.max, back.max, 1e-4f)
    }

    @Test
    fun badStoredValuesDecodeToNull() {
        assertNull(WallpaperBands.decode(null))
        assertNull(WallpaperBands.decode(""))
        assertNull(WallpaperBands.decode("0.1,0.2"))
        assertNull(WallpaperBands.decode(List(64) { "x" }.joinToString(",")))
    }

    @Test
    fun aPictureShorterThanTheBandsStillMeasures() {
        val bands = WallpaperBands.measure(IntArray(10 * 8) { white }, 10, 8, .05f)
        assertTrue(bands.darkInk(.9f, 1f))
    }
}
