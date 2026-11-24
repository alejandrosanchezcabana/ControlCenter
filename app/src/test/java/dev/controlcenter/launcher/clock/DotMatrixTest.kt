package dev.controlcenter.launcher.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DotMatrixTest {

    @Test
    fun `every clock character is a well-formed glyph`() {
        "0123456789:°-".forEach { char ->
            val glyph = DotMatrix.glyph(char)!!
            assertEquals("$char rows", DotMatrix.ROWS, glyph.size)
            assertTrue("$char ragged", glyph.all { it.length == glyph.first().length })
            assertTrue("$char only # and .", glyph.all { row -> row.all { it == '#' || it == '.' } })
            assertTrue("$char empty", glyph.any { '#' in it })
        }
    }

    @Test
    fun `digits are distinct`() {
        val digits = ('0'..'9').map { DotMatrix.glyph(it) }
        assertEquals(10, digits.toSet().size)
    }

    @Test
    fun `column count includes gaps and skips unknown characters`() {
        // 5 + 1 + 5 + 1 + 1 (colon) + 1 + 5 + 1 + 5
        assertEquals(25, DotMatrix.columns("12:41"))
        assertEquals(19, DotMatrix.columns("9:41"))
        assertEquals(5, DotMatrix.columns("a8"))
        assertEquals(0, DotMatrix.columns(""))
        assertNull(DotMatrix.glyph(' '))
    }

    @Test
    fun `digits of other scripts use the same glyphs`() {
        // Arabic-Indic "١٢:٤١" and Devanagari "९"
        assertEquals(DotMatrix.columns("12:41"), DotMatrix.columns("\u0661\u0662:\u0664\u0661"))
        assertEquals(DotMatrix.glyph('9'), DotMatrix.glyph('\u096F'))
    }

    @Test
    fun `temperatures can be drawn, including below zero`() {
        // 5 + 1 + 5 + 1 + 3 (degree)
        assertEquals(15, DotMatrix.columns("12°"))
        // 4 (minus) + 1 + 5 + 1 + 3
        assertEquals(14, DotMatrix.columns("-3°"))
        assertEquals(DotMatrix.glyph('-'), DotMatrix.glyph('\u2212'))
    }

    @Test
    fun `the colon's accent row is lit`() {
        assertEquals('#', DotMatrix.glyph(':')!![DotMatrix.COLON_ACCENT_ROW].single())
    }
}
