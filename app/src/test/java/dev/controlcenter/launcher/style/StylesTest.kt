package dev.controlcenter.launcher.style

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StylesTest {

    @Test
    fun `stored names parse, unknown or missing fall back`() {
        assertEquals(ClockStyle.Stacked, enumOrDefault("Stacked", ClockStyle.Classic))
        assertEquals(ClockStyle.Classic, enumOrDefault("Retired", ClockStyle.Classic))
        assertEquals(LookStyle.Default, enumOrDefault(null, LookStyle.Default))
    }

    @Test
    fun `five of each, icons never larger than the cache size`() {
        assertEquals(5, ClockStyle.entries.size)
        assertEquals(5, LookStyle.entries.size)
        LookStyle.entries.forEach { assertTrue(it.name, it.look.iconSize <= Look.MAX_ICON_SIZE) }
        assertTrue(LookStyle.TextOnly.look.iconSize == 0.dp)
    }
}
