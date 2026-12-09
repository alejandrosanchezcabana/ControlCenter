package dev.controlcenter.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetIdsTest {

    @Test
    fun `parse tolerates junk and duplicates`() {
        assertEquals(emptyList<Int>(), WidgetIds.parse(null))
        assertEquals(emptyList<Int>(), WidgetIds.parse(""))
        assertEquals(listOf(3, 7, 9), WidgetIds.parse("3, 7,x,,9,3"))
    }

    @Test
    fun `stack and row formats round-trip`() {
        val ids = listOf(12, 5, 40)
        assertEquals(ids, WidgetIds.parse(WidgetIds.format(ids)))
        val row = listOf(listOf(1, 2), listOf(5), listOf(7, 8))
        assertEquals(row, WidgetIds.parseRow(WidgetIds.formatRow(row)))
        assertEquals(listOf(listOf(1), listOf(2)), WidgetIds.parseRow("1;;2;x"))
    }

    @Test
    fun `add appends once, remove drops`() {
        assertEquals(listOf(1, 2), WidgetIds.add(listOf(1), 2))
        assertEquals(listOf(1, 2), WidgetIds.add(listOf(1, 2), 2))
        assertEquals(listOf(2), WidgetIds.remove(listOf(1, 2), 1))
    }

    @Test
    fun `row edits find cells by the widgets they hold`() {
        val row = listOf(listOf(1), listOf(2, 3))
        assertEquals(listOf(listOf(1), listOf(2, 3, 9)), WidgetIds.addToCellOf(row, 3, 9))
        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(9)), WidgetIds.addToCellOf(row, 42, 9))
        assertEquals(listOf(listOf(1), listOf(9), listOf(2, 3)), WidgetIds.insertCellAfter(row, 1, 9))
        assertEquals(listOf(listOf(9), listOf(1), listOf(2, 3)), WidgetIds.insertCellAfter(row, null, 9))
        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(9)), WidgetIds.insertCellAfter(row, 42, 9))
        assertEquals(listOf(listOf(2, 3)), WidgetIds.removeFromRow(row, 1))
        assertEquals(listOf(listOf(1), listOf(3)), WidgetIds.removeFromRow(row, 2))
        assertEquals(listOf(listOf(2, 3), listOf(1)), WidgetIds.moveCell(row, 0, 1))
        assertEquals(row, WidgetIds.moveCell(row, 0, -1))
        assertEquals(row, WidgetIds.moveCell(row, 7, 1))
    }

    @Test
    fun `orphans are host ids nothing uses`() {
        val used = listOf(listOf(1, 2), listOf(5))
        assertEquals(listOf(3, 9), WidgetIds.orphans(intArrayOf(1, 2, 3, 5, 9), used))
    }

    @Test
    fun `add targets round-trip through saved state`() {
        listOf(AddTarget.Page, AddTarget.RowCell(2), AddTarget.RowNewCell(7), AddTarget.RowNewCell(null)).forEach {
            assertEquals(it, AddTarget.decode(it.encode()))
        }
        assertNull(AddTarget.decode(null))
        assertNull(AddTarget.decode("cell:x"))
        assertNull(AddTarget.decode("bogus:1"))
    }

    @Test
    fun `cell widths follow the cell`() {
        val row = listOf(listOf(1, 2), listOf(3))
        val wide = WidgetIds.setWidth(row, emptyMap(), anchor = 2, width = CellWidth.Wide)
        assertEquals(CellWidth.Wide, WidgetIds.widthOf(listOf(1, 2), wide))
        assertEquals(CellWidth.Half, WidgetIds.widthOf(listOf(3), wide))
        // One entry per cell, even when set through another widget of it.
        val narrow = WidgetIds.setWidth(row, wide, anchor = 1, width = CellWidth.Narrow)
        assertEquals(mapOf(1 to CellWidth.Narrow), narrow)
        assertEquals(CellWidth.Narrow, WidgetIds.widthOf(listOf(1), narrow))
        assertEquals(wide, WidgetIds.setWidth(row, wide, anchor = 99, width = CellWidth.Narrow))
    }

    @Test
    fun `widths round-trip and prune`() {
        val widths = mapOf(1 to CellWidth.Wide, 3 to CellWidth.Narrow)
        assertEquals(widths, WidgetIds.parseWidths(WidgetIds.formatWidths(widths)))
        assertEquals(mapOf(1 to CellWidth.Wide), WidgetIds.parseWidths("1:Wide,x:Half,2:Huge"))
        assertEquals(mapOf(1 to CellWidth.Wide), WidgetIds.pruneWidths(listOf(listOf(1)), widths))
    }

    @Test
    fun `removing the widget a width is stored under keeps the cell's width`() {
        val row = listOf(listOf(1, 2), listOf(3))
        val widths = mapOf(2 to CellWidth.Wide)
        val after = WidgetIds.pruneWidths(WidgetIds.removeFromRow(row, 2), WidgetIds.rekeyWidth(row, widths, 2))
        assertEquals(CellWidth.Wide, WidgetIds.widthOf(listOf(1), after))
        // Last widget of its cell: nothing to move to, the cell is gone anyway.
        assertEquals(mapOf(3 to CellWidth.Narrow), WidgetIds.rekeyWidth(row, mapOf(3 to CellWidth.Narrow), 3))
        assertEquals(widths, WidgetIds.rekeyWidth(row, widths, 1))
    }

    @Test
    fun `extra pages keep empty pages and round-trip`() {
        val pages = listOf(listOf(12, 15), emptyList(), listOf(20))
        assertEquals(pages, WidgetIds.parsePages(WidgetIds.formatPages(pages)))
        assertEquals(listOf(emptyList<Int>()), WidgetIds.parsePages(WidgetIds.formatPages(listOf(emptyList()))))
        assertEquals(emptyList<List<Int>>(), WidgetIds.parsePages(""))
        assertEquals(emptyList<List<Int>>(), WidgetIds.parsePages(null))
    }

    @Test
    fun `adding to a page, or to a page that's gone`() {
        val pages = listOf(listOf(1), emptyList())
        assertEquals(listOf(listOf(1), listOf(7)), WidgetIds.addToPage(pages, 1, 7))
        assertEquals(listOf(listOf(1), emptyList(), listOf(7)), WidgetIds.addToPage(pages, 5, 7))
    }

    @Test
    fun `extra page target survives saved state`() {
        assertEquals(AddTarget.ExtraPage(2), AddTarget.decode(AddTarget.ExtraPage(2).encode()))
        assertEquals(null, AddTarget.decode("extra:-1"))
    }

    @Test
    fun replaceTargetRoundTrips() {
        assertEquals(AddTarget.Replace(9), AddTarget.decode(AddTarget.Replace(9).encode()))
        assertNull(AddTarget.decode("replace:x"))
    }

    @Test
    fun replacingKeepsPositionAndWidth() {
        val layout = WidgetLayout(
            row = listOf(listOf(1, 2), listOf(3)),
            page = listOf(4, 2),
            widths = mapOf(2 to CellWidth.Wide),
            extraPages = listOf(listOf(), listOf(5, 2)),
        )
        assertEquals(
            WidgetLayout(
                row = listOf(listOf(1, 7), listOf(3)),
                page = listOf(4, 7),
                widths = mapOf(7 to CellWidth.Wide),
                extraPages = listOf(listOf(), listOf(5, 7)),
            ),
            layout.replacing(old = 2, new = 7),
        )
    }

    @Test
    fun replacingAGoneWidgetIsNull() {
        assertNull(WidgetLayout(row = listOf(listOf(1))).replacing(old = 2, new = 7))
    }

    @Test
    fun `moveWithin shifts one widget and clamps at the ends`() {
        val stack = listOf(4, 8, 15)
        assertEquals(listOf(8, 4, 15), WidgetIds.moveWithin(stack, 4, 1))
        assertEquals(listOf(4, 15, 8), WidgetIds.moveWithin(stack, 15, -1))
        assertEquals(stack, WidgetIds.moveWithin(stack, 4, -1))
        assertEquals(stack, WidgetIds.moveWithin(stack, 15, 1))
        assertEquals(stack, WidgetIds.moveWithin(stack, 99, 1))
    }

    @Test
    fun `movingInStack reorders only the stack holding the widget`() {
        val layout = WidgetLayout(
            row = listOf(listOf(1, 2), listOf(3, 4)),
            page = listOf(5, 6),
            widths = mapOf(3 to CellWidth.Wide),
            extraPages = listOf(listOf(7, 8), emptyList()),
        )
        assertEquals(layout.copy(row = listOf(listOf(1, 2), listOf(4, 3))), layout.movingInStack(4, -1))
        assertEquals(layout.copy(page = listOf(6, 5)), layout.movingInStack(5, 1))
        assertEquals(layout.copy(extraPages = listOf(listOf(8, 7), emptyList())), layout.movingInStack(7, 1))
        assertEquals(layout, layout.movingInStack(42, 1))
        // The cell's width is keyed by a widget, not a position, so it survives the move.
        assertEquals(CellWidth.Wide, layout.movingInStack(4, -1).widthOf(listOf(4, 3)))
        assertEquals(listOf(3, 4), layout.stackOf(4))
        assertNull(layout.stackOf(42))
    }
}
