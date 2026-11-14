package dev.controlcenter.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RowHeightTest {

    @Test
    fun `stored names parse, unknown or missing fall back to medium`() {
        assertEquals(RowHeight.Tall, RowHeight.parse("Tall"))
        assertEquals(RowHeight.Medium, RowHeight.parse(null))
        assertEquals(RowHeight.Medium, RowHeight.parse("Huge"))
    }

    @Test
    fun `medium keeps the original height, and heights grow in order`() {
        assertEquals(168, RowHeight.Medium.dp)
        assertTrue(RowHeight.Short.dp < RowHeight.Medium.dp && RowHeight.Medium.dp < RowHeight.Tall.dp)
        assertEquals(RowHeight.Medium, WidgetLayout().height)
    }
}
