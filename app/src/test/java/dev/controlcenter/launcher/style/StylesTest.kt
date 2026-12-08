package dev.controlcenter.launcher.style

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StylesTest {

    @Test
    fun `stored names parse, unknown or missing fall back`() {
        assertEquals(ClockStyle.Centered, enumOrDefault("Centered", ClockStyle.Classic))
        // Bold and Stacked were removed: a stored one falls back.
        assertEquals(ClockStyle.Classic, enumOrDefault("Stacked", ClockStyle.Classic))
        assertEquals(ClockStyle.Classic, enumOrDefault("Retired", ClockStyle.Classic))
        assertEquals(LookStyle.Default, enumOrDefault(null, LookStyle.Default))
    }

    @Test
    fun `every look has an icon size, never larger than the cache size`() {
        LookStyle.entries.forEach {
            assertTrue(it.name, it.look.iconSize > 0.dp && it.look.iconSize <= Look.MAX_ICON_SIZE)
        }
    }

    @Test
    fun `icons follow the setting, not the look`() {
        assertEquals(IconStyle.Colour, StyleSettings().icons)
        val look = LookStyle.Industrial.look
        assertTrue(look.copy(icons = IconStyle.Mono).showIcons)
        assertTrue(!look.copy(icons = IconStyle.Off).showIcons)
        assertEquals(IconStyle.Mono, enumOrDefault("Mono", IconStyle.Colour))
    }
}
