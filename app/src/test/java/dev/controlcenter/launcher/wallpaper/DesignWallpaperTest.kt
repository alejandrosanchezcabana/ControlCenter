package dev.controlcenter.launcher.wallpaper

import org.junit.Assert.assertEquals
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
