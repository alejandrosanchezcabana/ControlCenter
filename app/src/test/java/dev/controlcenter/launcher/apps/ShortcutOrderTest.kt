package dev.controlcenter.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutOrderTest {

    private data class S(val id: String, val manifest: Boolean, val rank: Int)

    private fun pick(items: List<S>, max: Int = 4) = ShortcutOrder.pick(items, S::manifest, S::rank, max).map { it.id }

    @Test
    fun `manifest shortcuts come first, each group by rank`() {
        val items = listOf(S("d1", false, 1), S("m2", true, 2), S("d0", false, 0), S("m0", true, 0))
        assertEquals(listOf("m0", "m2", "d0", "d1"), pick(items))
    }

    @Test
    fun `keeps at most max`() {
        val items = (0 until 7).map { S("d$it", false, it) }
        assertEquals(listOf("d0", "d1", "d2", "d3"), pick(items))
    }

    @Test
    fun `nothing in, nothing out`() {
        assertEquals(emptyList<String>(), pick(emptyList()))
    }
}
