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
}
