package dev.controlcenter.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetIdsTest {

    @Test
    fun `parse tolerates junk and duplicates`() {
        assertEquals(emptyList<Int>(), WidgetIds.parse(null))
        assertEquals(emptyList<Int>(), WidgetIds.parse(""))
        assertEquals(listOf(3, 7, 9), WidgetIds.parse("3, 7,x,,9,3"))
    }

    @Test
    fun `format round-trips`() {
        val ids = listOf(12, 5, 40)
        assertEquals(ids, WidgetIds.parse(WidgetIds.format(ids)))
    }

    @Test
    fun `add appends once, remove drops`() {
        assertEquals(listOf(1, 2), WidgetIds.add(listOf(1), 2))
        assertEquals(listOf(1, 2), WidgetIds.add(listOf(1, 2), 2))
        assertEquals(listOf(2), WidgetIds.remove(listOf(1, 2), 1))
    }

    @Test
    fun `orphans are host ids no stack uses`() {
        val stacks = listOf(listOf(1, 2), listOf(5))
        assertEquals(listOf(3, 9), WidgetIds.orphans(intArrayOf(1, 2, 3, 5, 9), stacks))
    }
}
