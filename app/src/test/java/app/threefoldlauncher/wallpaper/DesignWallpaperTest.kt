package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class DesignWallpaperTest {
    /**
     * Launcher text is light in dark mode and dark in light mode, never coloured.
     * - **Dark versions:** ground and fills stay deep enough for light text (about #E4E2E6) at 4.5:1 or better.
     * - **Light versions:** they stay pale. That keeps dark text at about 10:1, and keeps the picture light enough
     *   overall that Android offers dark text for it as a static wallpaper too.
     */
    @Test
    fun darkVersionsAreDeep() {
        for (design in DesignWallpaper.entries) {
            for (color in listOf(design.dark.ground) + design.dark.fills.toList()) {
                val l = luminance(color)
                assertTrue("${design.name} dark: #${hex(color)} luminance $l is too light for light text", l <= DEEP_MAX)
            }
        }
    }

    @Test
    fun lightVersionsArePale() {
        for (design in DesignWallpaper.entries) {
            val ground = luminance(design.light.ground)
            assertTrue("${design.name} light: ground luminance $ground is too dark", ground >= PALE_GROUND_MIN)
            for (color in design.light.fills) {
                val l = luminance(color)
                assertTrue("${design.name} light: #${hex(color)} luminance $l is too dark for dark text", l >= PALE_FILL_MIN)
            }
        }
    }

    @Test
    fun bothVersionsHaveTheSameFills() {
        for (design in DesignWallpaper.entries) {
            assertEquals(design.name, design.dark.fills.size, design.light.fills.size)
        }
    }

    /** Regression for #178: Dial's pointer sat behind the favorites. Accents stay out of the content zones. */
    @Test
    fun accentsStayOutOfTheContentZones() {
        val screens = listOf(1080f to 2400f, 1080f to 1920f, 1440f to 1080f, 1080f to 1440f) // 9:20, 9:16, 4:3 both ways
        val quiet = DesignWallpaper.entries.filterNot { it.bold }
        for (design in quiet) {
            for ((w, h) in screens) {
                val accents = design.accents(w, h)
                assertTrue("${design.name} has no accent bounds", accents.isNotEmpty())
                for (accent in accents) {
                    for (zone in ContentZones.zones(w, h)) {
                        assertFalse("${design.name} at ${w}x$h: accent $accent crosses $zone", accent.intersects(zone))
                    }
                    assertTrue("${design.name} at ${w}x$h: accent $accent is off the screen", accent.right > 0f && accent.left < w)
                }
            }
        }
    }

    @Test
    fun zonesCoverTheFavoritesAndSearch() {
        val (column, search) = ContentZones.zones(1080f, 2400f)
        // A favorite row in the lower half, just right of the side padding, and the search field.
        assertTrue(Stage(70f, 1700f, 500f, 1760f).intersects(column))
        assertTrue(Stage(60f, 2150f, 1020f, 2250f).intersects(search))
        assertFalse(Stage(0f, 1700f, 50f, 1760f).intersects(column))
    }

    @Test
    fun luminanceMatchesWcag() {
        assertEquals(0.0, luminance(0xFF000000.toInt()), 1e-9)
        assertEquals(1.0, luminance(0xFFFFFFFF.toInt()), 1e-9)
    }

    /** WCAG relative luminance of an ARGB colour. */
    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = (argb shr shift and 0xFF) / 255.0
            return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }

    private fun hex(argb: Int) = "%06X".format(argb and 0xFFFFFF)

    private companion object {
        /** 4.5:1 against light text of luminance ≈ 0.76: (0.76 + 0.05) / 4.5 − 0.05. */
        const val DEEP_MAX = .12
        const val PALE_GROUND_MIN = .8
        const val PALE_FILL_MIN = .55
    }
}
