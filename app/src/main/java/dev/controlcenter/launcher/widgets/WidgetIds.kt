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

    /** Adds [id] to the stack in [cell]; a cell that no longer exists becomes a new one at the end. */
    fun addToCell(row: List<List<Int>>, cell: Int, id: Int): List<List<Int>> =
        if (cell in row.indices) row.mapIndexed { i, ids -> if (i == cell) add(ids, id) else ids } else row + listOf(listOf(id))

    /** A new cell holding [id], inserted at [index] (clamped). */
    fun insertCell(row: List<List<Int>>, index: Int, id: Int): List<List<Int>> =
        row.toMutableList().apply { add(index.coerceIn(0, size), listOf(id)) }

    /** Removes [id] wherever it is; a cell left empty disappears. */
    fun removeFromRow(row: List<List<Int>>, id: Int): List<List<Int>> =
        row.map { it - id }.filter { it.isNotEmpty() }

    /** Swaps the cell at [index] with its neighbour [delta] places away (clamped). */
    fun moveCell(row: List<List<Int>>, index: Int, delta: Int): List<List<Int>> {
        if (index !in row.indices) return row
        val to = (index + delta).coerceIn(0, row.lastIndex)
        return row.toMutableList().apply { add(to, removeAt(index)) }
    }

    /** Ids the system still holds for this host but nothing uses (failed or abandoned adds). */
    fun orphans(hostIds: IntArray, used: Collection<List<Int>>): List<Int> {
        val all = used.flatten().toSet()
        return hostIds.filter { it !in all }
    }
}
