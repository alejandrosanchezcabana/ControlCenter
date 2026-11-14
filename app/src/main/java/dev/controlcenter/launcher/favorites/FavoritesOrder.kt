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
}
