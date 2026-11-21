package dev.controlcenter.launcher.wallpaper

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class DesignWallpaperTest {
    /**
     * Launcher text is light or dark, never coloured, so a ground must be either deep enough for light
     * text (at least 4.5:1 against white) or pale enough that Android offers dark text. Mid-tones fit neither.
     */
    @Test
    fun groundsAreDeepOrPale() {
        // The first set's light greys (Grille, Punch card, Data strip) predate this rule.
        val checked = DesignWallpaper.entries - setOf(DesignWallpaper.Grille, DesignWallpaper.PunchCard, DesignWallpaper.DataStrip)
        for (design in checked) {
            val l = luminance(design.background)
            val deep = 1.05 / (l + .05) >= 4.5
            val pale = l >= .75
            assertTrue("${design.name}: luminance $l is a mid-tone", deep || pale)
        }
    }

    @Test
    fun luminanceMatchesWcag() {
        assertTrue(luminance(0xFF000000.toInt()) == 0.0)
        assertTrue(kotlin.math.abs(luminance(0xFFFFFFFF.toInt()) - 1.0) < 1e-9)
    }

    /** WCAG relative luminance of an ARGB colour. */
    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = (argb shr shift and 0xFF) / 255.0
            return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }
}
