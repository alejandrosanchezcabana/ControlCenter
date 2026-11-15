package dev.controlcenter.launcher.favorites

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesOrderTest {

    @Test
    fun `toggle adds at the end and removes`() {
        assertEquals(listOf("a", "b"), FavoritesOrder.toggle(listOf("a"), "b"))
        assertEquals(listOf("b"), FavoritesOrder.toggle(listOf("a", "b"), "a"))
    }

    @Test
    fun `move swaps with visible neighbours`() {
        val keys = listOf("a", "b", "c")
        val all = keys.toSet()
        assertEquals(listOf("a", "c", "b"), FavoritesOrder.move(keys, "c", -1, all))
        assertEquals(listOf("b", "a", "c"), FavoritesOrder.move(keys, "a", 1, all))
    }

    @Test
    fun `move skips hidden keys and keeps their slots`() {
        // "b" is uninstalled: moving "c" up must swap it with "a".
        val keys = listOf("a", "b", "c")
        assertEquals(listOf("c", "b", "a"), FavoritesOrder.move(keys, "c", -1, setOf("a", "c")))
    }

    @Test
    fun `move at the ends or of an unknown key is a no-op`() {
        val keys = listOf("a", "b")
        val all = keys.toSet()
        assertEquals(keys, FavoritesOrder.move(keys, "a", -1, all))
        assertEquals(keys, FavoritesOrder.move(keys, "b", 1, all))
        assertEquals(keys, FavoritesOrder.move(keys, "x", 1, all))
        assertEquals(keys, FavoritesOrder.move(keys, "a", 1, setOf("a")))
    }

    @Test
    fun `moves stop at the ends of each group`() {
        val keys = listOf("a", "b", "c", "d")
        val groups = mapOf("a" to "always", "b" to "always", "c" to "work", "d" to "always")
        val moves = FavoritesOrder.moves(keys, groups)
        assertEquals(FavoritesOrder.Moves(up = false, down = true), moves["a"])
        assertEquals(FavoritesOrder.Moves(up = true, down = true), moves["b"])
        // Alone in its group: nowhere to go.
        assertEquals(FavoritesOrder.Moves(up = false, down = false), moves["c"])
        assertEquals(FavoritesOrder.Moves(up = true, down = false), moves["d"])
    }

    @Test
    fun `a key without a group cannot move`() {
        val moves = FavoritesOrder.moves(listOf("a", "b"), mapOf("b" to "always"))
        assertEquals(FavoritesOrder.Moves(up = false, down = false), moves["a"])
        assertEquals(FavoritesOrder.Moves(up = false, down = false), moves["b"])
    }
}
