package dev.controlcenter.launcher.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AppTagsTest {

    @Test
    fun `clean collapses whitespace and caps the length`() {
        assertEquals("Stock apps", AppTags.clean("  Stock\t\n apps "))
        assertEquals(AppTags.MAX_LENGTH, AppTags.clean("x".repeat(100)).length)
        assertEquals("", AppTags.clean(" \t "))
    }

    @Test
    fun `id ignores case and accents`() {
        assertEquals(AppTags.id("Música"), AppTags.id(" musica "))
    }

    @Test
    fun `encode and decode round trip, skipping bad lines and duplicates`() {
        val tags = mapOf("0/a.b/.Main" to listOf("Stocks", "Money"), "0/c.d/.Main" to listOf("Games"))
        assertEquals(tags, AppTags.decode(AppTags.encode(tags)))
        assertEquals(
            mapOf("k" to listOf("Stocks")),
            AppTags.decode("k\tStocks\tstocks\t \n\n\tOrphan\nempty"),
        )
        assertEquals(emptyMap<String, List<String>>(), AppTags.decode(null))
    }

    @Test
    fun `add reuses an existing spelling and ignores blanks and repeats`() {
        var tags = AppTags.add(emptyMap(), "a", " Stocks ")
        tags = AppTags.add(tags, "b", "stocks")
        assertEquals(mapOf("a" to listOf("Stocks"), "b" to listOf("Stocks")), tags)
        assertSame(tags, AppTags.add(tags, "a", "STOCKS"))
        assertSame(tags, AppTags.add(tags, "a", "  "))
    }

    @Test
    fun `remove and delete drop apps left without tags`() {
        val tags = mapOf("a" to listOf("Stocks", "Money"), "b" to listOf("Stocks"))
        assertEquals(mapOf("a" to listOf("Money"), "b" to listOf("Stocks")), AppTags.remove(tags, "a", "stocks"))
        assertEquals(mapOf("a" to listOf("Stocks", "Money")), AppTags.remove(tags, "b", "Stocks"))
        assertSame(tags, AppTags.remove(tags, "c", "Stocks"))
        assertEquals(mapOf("a" to listOf("Money")), AppTags.delete(tags, "STOCKS"))
    }

    @Test
    fun `group lists installed apps only, in their order`() {
        val tags = mapOf("a" to listOf("Stocks"), "b" to listOf("stocks", "Games"), "gone" to listOf("Old"))
        assertEquals(
            listOf(AppTags.Tag("stocks", listOf("b", "a")), AppTags.Tag("Games", listOf("b"))),
            AppTags.group(tags, listOf("b", "a")),
        )
        assertEquals(emptyList<AppTags.Tag>(), AppTags.group(tags, listOf("x")))
    }

    @Test
    fun `chip shows the first tag and counts the rest`() {
        assertEquals(null, AppTags.chip(emptyList()))
        assertEquals(AppTags.Chip("Car", 0), AppTags.chip(listOf("Car")))
        assertEquals(AppTags.Chip("Finance", 2), AppTags.chip(listOf("Finance", "Travel", "Work")))
    }

    @Test
    fun `chip leaves out the open tag, matched like any tag`() {
        assertEquals(null, AppTags.chip(listOf("Car"), except = "car "))
        assertEquals(AppTags.Chip("Travel", 0), AppTags.chip(listOf("Finance", "Travel"), except = "FINANCE"))
        assertEquals(AppTags.Chip("Finance", 0), AppTags.chip(listOf("Finance", "Travel"), except = "Travel"))
    }
}
