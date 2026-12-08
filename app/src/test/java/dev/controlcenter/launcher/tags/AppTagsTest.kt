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
    fun `shown leaves out the open tag, matched like any tag`() {
        assertEquals(listOf("Finance", "Travel"), AppTags.shown(listOf("Finance", "Travel")))
        assertEquals(emptyList<String>(), AppTags.shown(listOf("Car"), except = "car "))
        assertEquals(listOf("Travel"), AppTags.shown(listOf("Finance", "Travel"), except = "FINANCE"))
    }

    private val more = { hidden: Int -> 10 + hidden }

    @Test
    fun `fit shows every chip that fits`() {
        assertEquals(0, AppTags.fit(emptyList(), more, 100, 5))
        assertEquals(3, AppTags.fit(listOf(20, 20, 20), more, 70, 5))
    }

    @Test
    fun `fit leaves room for the plus count`() {
        // Two chips fit alone (45) but not with "+1" (45 + 5 + 11 = 61), so one shows, then "+2".
        assertEquals(1, AppTags.fit(listOf(20, 20, 20), more, 60, 5))
        assertEquals(2, AppTags.fit(listOf(20, 20, 20), more, 61, 5))
    }

    @Test
    fun `fit always shows the first chip`() {
        assertEquals(1, AppTags.fit(listOf(80, 20), more, 10, 5))
        assertEquals(1, AppTags.fit(listOf(80), more, 0, 5))
    }

    @Test
    fun `forget drops the matching apps only`() {
        val tags = mapOf("0/a/.A" to listOf("Work"), "0/ab/.A" to listOf("Work"), "0/b/.B" to listOf("Fun"))
        assertEquals(
            mapOf("0/ab/.A" to listOf("Work"), "0/b/.B" to listOf("Fun")),
            AppTags.forget(tags, dev.controlcenter.launcher.apps.AppKeys.ofPackage(0, "a")),
        )
    }
}
