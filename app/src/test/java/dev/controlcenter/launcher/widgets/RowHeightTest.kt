package dev.controlcenter.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RowHeightTest {

    @Test
    fun `stored names parse, unknown or missing fall back to tall`() {
        assertEquals(RowHeight.Short, RowHeight.parse("Short"))
        assertEquals(RowHeight.Tall, RowHeight.parse(null))
        assertEquals(RowHeight.Tall, RowHeight.parse("Huge"))
    }

    @Test
    fun `tall keeps the original height and is the default, and heights grow in order`() {
        assertEquals(168, RowHeight.Tall.dp)
        assertTrue(RowHeight.Short.dp < RowHeight.Medium.dp && RowHeight.Medium.dp < RowHeight.Tall.dp)
        assertEquals(RowHeight.Tall, WidgetLayout().height)
    }

    @Test
    fun `old names keep their height on screen`() {
        assertEquals(RowHeight.Medium, RowHeight.read(null, "Short"))
        assertEquals(RowHeight.Tall, RowHeight.read(null, "Medium"))
        assertEquals(RowHeight.Tall, RowHeight.read(null, "Tall"))
        assertEquals(RowHeight.Tall, RowHeight.read(null, null))
        assertEquals(RowHeight.Tall, RowHeight.read(null, "Huge"))
    }

    @Test
    fun `a new value wins over an old one`() {
        assertEquals(RowHeight.Short, RowHeight.read("Short", "Tall"))
        assertEquals(RowHeight.Tall, RowHeight.read("Huge", "Short"))
    }
}
