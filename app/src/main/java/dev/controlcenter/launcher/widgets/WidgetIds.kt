package dev.controlcenter.launcher.widgets

/** Pure helpers for the stored, ordered widget ids of a stack ("12,15,20"). */
object WidgetIds {

    fun parse(stored: String?): List<Int> =
        stored?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.distinct() ?: emptyList()

    fun format(ids: List<Int>): String = ids.joinToString(",")

    fun add(ids: List<Int>, id: Int): List<Int> = if (id in ids) ids else ids + id

    fun remove(ids: List<Int>, id: Int): List<Int> = ids - id

    /** Ids the system still holds for this host but no stack uses (failed or abandoned adds). */
    fun orphans(hostIds: IntArray, stacks: Collection<List<Int>>): List<Int> {
        val used = stacks.flatten().toSet()
        return hostIds.filter { it !in used }
    }
}
