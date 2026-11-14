package dev.controlcenter.launcher.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedListTest {

    private val verge = "https://www.theverge.com/rss/index.xml"
    private val cnbc = FeedList.CATALOG.first { it.name == "CNBC" }.url
    private val mine = "https://example.com/feed"

    @Test
    fun `fresh install gets the whole catalog with only the originals on`() {
        val entries = FeedList.resolve(saved = null, disabled = emptySet(), savedVersion = 0)
        assertEquals(FeedList.CATALOG.map { it.url }, entries.map { it.url })
        assertEquals(4, entries.count { it.enabled })
        assertTrue(entries.first { it.url == verge }.enabled)
        assertFalse(entries.first { it.url == cnbc }.enabled)
    }

    @Test
    fun `a list saved before the catalog gets the new feeds appended and off`() {
        val entries = FeedList.resolve(saved = listOf(mine, verge), disabled = emptySet(), savedVersion = 0)
        assertEquals(listOf(FeedEntry(mine, true), FeedEntry(verge, true)), entries.take(2))
        val added = entries.drop(2)
        assertTrue(added.none { it.enabled })
        assertTrue(added.any { it.url == cnbc })
        // The other originals were removed by the user before; they stay removed.
        assertTrue(added.none { it.url == "https://hnrss.org/frontpage" })
    }

    @Test
    fun `a current list keeps removals and on-off state`() {
        val entries = FeedList.resolve(saved = listOf(verge, cnbc), disabled = setOf(verge), savedVersion = FeedList.CATALOG_VERSION)
        assertEquals(listOf(FeedEntry(verge, false), FeedEntry(cnbc, true)), entries)
        assertTrue(FeedList.resolve(saved = emptyList(), disabled = emptySet(), savedVersion = FeedList.CATALOG_VERSION).isEmpty())
    }

    @Test
    fun `adding switches on an existing feed instead of duplicating it`() {
        val entries = listOf(FeedEntry(verge, true), FeedEntry(cnbc, false))
        assertEquals(listOf(FeedEntry(verge, true), FeedEntry(cnbc, true)), FeedList.add(entries, cnbc))
        assertEquals(entries + FeedEntry(mine, true), FeedList.add(entries, mine))
    }

    @Test
    fun `moves stay within feeds that are on or off alike`() {
        val a = FeedEntry("https://a", true)
        val off = FeedEntry("https://off", false)
        val b = FeedEntry("https://b", true)
        val entries = listOf(a, off, b)
        assertEquals(listOf(b, off, a), FeedList.move(entries, b.url, -1))
        assertEquals(entries, FeedList.move(entries, off.url, 1))
        assertEquals(entries, FeedList.move(entries, "https://missing", 1))
    }

    @Test
    fun `shipped feeds are named from the catalog`() {
        val snapshot = News.update(cnbc, null, ParsedFeed("US Top News and Analysis", listOf(FeedItem("x", "https://cnbc.com/x", 1))), now = 0)
        assertEquals("CNBC", snapshot.title)
        assertEquals("CNBC", snapshot.articles.single().source)
        assertEquals("Mine", News.update(mine, null, ParsedFeed("Mine", emptyList()), now = 0).title)
    }

    @Test
    fun `remove and switch`() {
        val entries = listOf(FeedEntry(verge, true), FeedEntry(cnbc, false))
        assertEquals(listOf(FeedEntry(cnbc, false)), FeedList.remove(entries, verge))
        assertEquals(listOf(FeedEntry(verge, false), FeedEntry(cnbc, false)), FeedList.setEnabled(entries, verge, false))
    }

    @Test
    fun `catalog urls are unique, valid and categorised`() {
        assertEquals(FeedList.CATALOG.size, FeedList.CATALOG.map { it.url }.toSet().size)
        for (feed in FeedList.CATALOG) {
            assertEquals(feed.url, News.normalizeFeedUrl(feed.url))
            assertTrue(feed.since <= FeedList.CATALOG_VERSION)
        }
        assertEquals(FeedCategory.Finance, FeedList.category(cnbc))
        assertEquals(FeedCategory.Other, FeedList.category(mine))
    }
}
