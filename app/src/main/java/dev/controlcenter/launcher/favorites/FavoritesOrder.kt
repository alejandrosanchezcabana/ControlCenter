package dev.controlcenter.launcher.favorites

/** Pure list operations on the stored favorite keys. */
object FavoritesOrder {

    fun toggle(keys: List<String>, key: String): List<String> =
        if (key in keys) keys - key else keys + key

    /**
     * Moves [key] by [delta] places among the [visible] keys (negative = up), clamped at the ends.
     * Stored keys that aren't visible (uninstalled apps, a profile that's off) keep their slots,
     * so a move always changes what's on screen.
     */
    fun move(keys: List<String>, key: String, delta: Int, visible: Set<String>): List<String> {
        val slots = keys.indices.filter { keys[it] in visible }
        val from = slots.indexOfFirst { keys[it] == key }
        if (from < 0) return keys
        val to = (from + delta).coerceIn(0, slots.lastIndex)
        if (to == from) return keys
        val order = slots.map { keys[it] }.toMutableList().apply { add(to, removeAt(from)) }
        return keys.toMutableList().apply { slots.forEachIndexed { i, slot -> this[slot] = order[i] } }
    }

    /** Which way each shown favorite can move, given the group it moves within. */
    data class Moves(val up: Boolean, val down: Boolean)

    /**
     * For the shown [keys] in screen order: a key can move up if an earlier key shares its group,
     * and down if a later one does. A key with no group can't move at all.
     */
    fun moves(keys: List<String>, groupOf: Map<String, String>): Map<String, Moves> {
        val seen = mutableSetOf<String>()
        val up = keys.associateWith { key -> groupOf[key]?.let { !seen.add(it) } ?: false }
        seen.clear()
        val down = keys.asReversed().associateWith { key -> groupOf[key]?.let { !seen.add(it) } ?: false }
        return keys.associateWith { Moves(up.getValue(it), down.getValue(it)) }
    }
}
