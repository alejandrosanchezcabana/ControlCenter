package dev.controlcenter.launcher.widgets

/**
 * Pure helpers for stored widget ids. A stack is "12,15,20"; the Main row is its cells
 * joined with ';' ("12,15;20;31").
 */
object WidgetIds {

    fun parse(stored: String?): List<Int> =
        stored?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.distinct() ?: emptyList()

    fun format(ids: List<Int>): String = ids.joinToString(",")

    fun add(ids: List<Int>, id: Int): List<Int> = if (id in ids) ids else ids + id

    fun remove(ids: List<Int>, id: Int): List<Int> = ids - id

    fun parseRow(stored: String?): List<List<Int>> =
        stored?.split(';')?.map(::parse)?.filter { it.isNotEmpty() } ?: emptyList()

    fun formatRow(row: List<List<Int>>): String = row.filter { it.isNotEmpty() }.joinToString(";", transform = ::format)

    /** Adds [id] to the cell holding [anchor]; if that widget is gone, [id] gets a new cell at the end. */
    fun addToCellOf(row: List<List<Int>>, anchor: Int, id: Int): List<List<Int>> {
        val cell = row.indexOfFirst { anchor in it }
        return if (cell >= 0) row.mapIndexed { i, ids -> if (i == cell) add(ids, id) else ids } else row + listOf(listOf(id))
    }

    /** A new cell holding [id] right after the cell holding [after] (null: first; gone: last). */
    fun insertCellAfter(row: List<List<Int>>, after: Int?, id: Int): List<List<Int>> {
        val index = if (after == null) 0 else row.indexOfFirst { after in it }.let { if (it < 0) row.size else it + 1 }
        return row.toMutableList().apply { add(index, listOf(id)) }
    }

    /** Removes [id] wherever it is; a cell left empty disappears. */
    fun removeFromRow(row: List<List<Int>>, id: Int): List<List<Int>> =
        row.map { it - id }.filter { it.isNotEmpty() }

    /** Swaps the cell at [index] with its neighbour [delta] places away (clamped). */
    fun moveCell(row: List<List<Int>>, index: Int, delta: Int): List<List<Int>> {
        if (index !in row.indices) return row
        val to = (index + delta).coerceIn(0, row.lastIndex)
        return row.toMutableList().apply { add(to, removeAt(index)) }
    }

    /** Moves [id] [delta] places within [ids] (clamped); unchanged if [id] isn't there. */
    fun moveWithin(ids: List<Int>, id: Int, delta: Int): List<Int> {
        val from = ids.indexOf(id)
        if (from < 0) return ids
        val to = (from + delta).coerceIn(0, ids.lastIndex)
        return ids.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Extra pages as "p:12,15;p:;p:20": the prefix keeps empty pages; "" or null is none. */
    fun parsePages(stored: String?): List<List<Int>> =
        if (stored.isNullOrEmpty()) emptyList() else stored.split(';').map { parse(it.removePrefix(PAGE_PREFIX)) }

    fun formatPages(pages: List<List<Int>>): String = pages.joinToString(";") { PAGE_PREFIX + format(it) }

    /** Adds [id] to extra page [index]; a page that no longer exists becomes a new last page. */
    fun addToPage(pages: List<List<Int>>, index: Int, id: Int): List<List<Int>> =
        if (index in pages.indices) pages.mapIndexed { i, ids -> if (i == index) add(ids, id) else ids } else pages + listOf(listOf(id))

    private const val PAGE_PREFIX = "p:"

    /** "12:Wide,20:Narrow" → map; unknown names are dropped. */
    fun parseWidths(stored: String?): Map<Int, CellWidth> =
        stored?.split(',')?.mapNotNull { entry ->
            val (id, name) = entry.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            val width = CellWidth.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            id.trim().toIntOrNull()?.let { it to width }
        }?.toMap() ?: emptyMap()

    fun formatWidths(widths: Map<Int, CellWidth>): String =
        widths.entries.joinToString(",") { "${it.key}:${it.value.name}" }

    /** A cell's width is stored under one of its widgets; see [rekeyWidth] for removals. */
    fun widthOf(cell: List<Int>, widths: Map<Int, CellWidth>): CellWidth =
        cell.firstNotNullOfOrNull { widths[it] } ?: CellWidth.Half

    /** Sets the width of the cell holding [anchor], keeping one entry per cell. */
    fun setWidth(row: List<List<Int>>, widths: Map<Int, CellWidth>, anchor: Int, width: CellWidth): Map<Int, CellWidth> {
        val cell = row.firstOrNull { anchor in it } ?: return widths
        return widths - cell.toSet() + (anchor to width)
    }

    /**
     * Before [id] is removed: if the cell's width is stored under it, move the width to another
     * widget of the same cell so the cell keeps its size.
     */
    fun rekeyWidth(row: List<List<Int>>, widths: Map<Int, CellWidth>, id: Int): Map<Int, CellWidth> {
        val width = widths[id] ?: return widths
        val other = row.firstOrNull { id in it }?.firstOrNull { it != id } ?: return widths
        return widths - id + (other to width)
    }

    /** Drops widths of widgets no longer in the row. */
    fun pruneWidths(row: List<List<Int>>, widths: Map<Int, CellWidth>): Map<Int, CellWidth> {
        val present = row.flatten().toSet()
        return widths.filterKeys { it in present }
    }

    /** Ids the system still holds for this host but nothing uses (failed or abandoned adds). */
    fun orphans(hostIds: IntArray, used: Collection<List<Int>>): List<Int> {
        val all = used.flatten().toSet()
        return hostIds.filter { it !in all }
    }
}
