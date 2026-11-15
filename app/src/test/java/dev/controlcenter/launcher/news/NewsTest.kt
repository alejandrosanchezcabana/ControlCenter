package dev.controlcenter.launcher.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsTest {

    private val a = "https://a.example/feed"
    private val b = "https://b.example/feed"

    @Test
    fun `update keeps old articles when a feed fails`() {
        val old = News.update(a, null, ParsedFeed("A", listOf(FeedItem("x", "https://a.example/x", 10))), now = 100)
        val failed = News.update(a, old, null, now = 200)
        assertTrue(failed.failed)
        assertEquals(old.articles, failed.articles)
        assertEquals(100, failed.fetchedAt)

        val never = News.update(b, null, null, now = 200)
        assertTrue(never.failed)
        assertTrue(never.articles.isEmpty())
    }

    @Test
    fun `undated items keep the time they were first seen`() {
        val first = News.update(a, null, ParsedFeed("", listOf(FeedItem("x", "https://a.example/x", null))), now = 100)
        assertEquals("a.example", first.title)
        assertEquals(100, first.articles.single().publishedAt)
        val second = News.update(a, first, ParsedFeed("", listOf(FeedItem("x", "https://a.example/x", null))), now = 500)
        assertEquals(100, second.articles.single().publishedAt)
    }

    @Test
    fun `timeline merges configured feeds newest first without duplicates`() {
        val snapA = News.update(a, null, ParsedFeed("A", listOf(FeedItem("old", "https://x/1", 1), FeedItem("shared", "https://x/s", 5))), 0)
        val snapB = News.update(b, null, ParsedFeed("B", listOf(FeedItem("new", "https://x/2", 9), FeedItem("shared", "https://x/s", 5))), 0)
        val timeline = News.timeline(listOf(a, b), listOf(snapA, snapB))
        assertEquals(listOf("new", "shared", "old"), timeline.map { it.title })
        assertEquals("A", timeline[1].source)
        assertEquals(listOf("new", "shared"), News.timeline(listOf(b, "https://gone"), listOf(snapA, snapB)).map { it.title })
        assertTrue(News.timeline(emptyList(), listOf(snapA)).isEmpty())
    }

    @Test
    fun `normalizes feed urls`() {
        assertEquals("https://example.com/feed", News.normalizeFeedUrl(" example.com/feed "))
        assertEquals("https://example.com/rss", News.normalizeFeedUrl("http://example.com/rss"))
        assertNull(News.normalizeFeedUrl(""))
        assertNull(News.normalizeFeedUrl("not a url"))
        assertNull(News.normalizeFeedUrl("ftp://example.com/feed"))
        assertNull(News.normalizeFeedUrl("localhost"))
    }

    @Test
    fun `cache round trips and survives garbage`() {
        val items = listOf(FeedItem("x", "https://a.example/x", 10), FeedItem("y", "https://a.example/y", 20, "https://a.example/y.jpg"))
        val snapshot = News.update(a, null, ParsedFeed("A", items), now = 100)
        assertEquals(listOf(null, "https://a.example/y.jpg"), snapshot.articles.map { it.image })
        val failed = News.update(b, null, null, now = 100)
        assertEquals(listOf(snapshot, failed), News.decode(News.encode(listOf(snapshot, failed))))
        assertTrue(News.decode("{nope").isEmpty())
        assertTrue(News.decode("""{"version":99,"feeds":[]}""").isEmpty())
    }

    @Test
    fun `page images are looked up once per article and kept across refreshes`() {
        val feed = ParsedFeed(
            "A",
            listOf(
                FeedItem("old", "https://a.example/old", 10),
                FeedItem("new", "https://a.example/new", 30),
                FeedItem("pictured", "https://a.example/pic", 20, "https://a.example/pic.jpg"),
            ),
        )
        val first = listOf(News.update(a, null, feed, now = 100))
        assertEquals(listOf("https://a.example/new", "https://a.example/old"), News.pageLookups(first, limit = 5))
        assertEquals(listOf("https://a.example/new"), News.pageLookups(first, limit = 1))

        val looked = News.withPageImages(first, mapOf("https://a.example/new" to "https://a.example/new.jpg", "https://a.example/old" to null))
        assertEquals(emptyList<String>(), News.pageLookups(looked, limit = 5))
        assertEquals(listOf("https://a.example/old", "https://a.example/new.jpg", "https://a.example/pic.jpg"), looked[0].articles.map { it.image ?: it.link })

        // The next refresh brings the same items without images; what the pages gave is kept.
        val again = News.update(a, looked[0], feed, now = 200)
        assertEquals(looked[0].articles, again.articles)
        assertEquals(looked, News.decode(News.encode(looked)))
    }

    @Test
    fun `pages that keep failing are tried after new ones and given up on`() {
        val feed = ParsedFeed("A", listOf(FeedItem("flaky", "https://a.example/flaky", 30), FeedItem("older", "https://a.example/older", 10)))
        var snapshot = News.update(a, null, feed, now = 100)
        val flaky = "https://a.example/flaky"
        snapshot = News.withPageImages(listOf(snapshot), emptyMap(), setOf(flaky)).single()
        // A failed try sends it behind the untried older article, and survives a refresh and the cache.
        assertEquals(listOf("https://a.example/older", flaky), News.pageLookups(listOf(snapshot), limit = 5))
        snapshot = News.update(a, snapshot, feed, now = 200)
        assertEquals(snapshot, News.decode(News.encode(listOf(snapshot))).single())
        assertEquals(1, snapshot.articles.first { it.link == flaky }.pageTries)
        repeat(News.MAX_PAGE_TRIES - 1) { snapshot = News.withPageImages(listOf(snapshot), emptyMap(), setOf(flaky)).single() }
        assertEquals(listOf("https://a.example/older"), News.pageLookups(listOf(snapshot), limit = 5))
    }

    @Test
    fun `ages use the largest whole unit`() {
        val minute = 60_000L
        assertEquals(Age(0, AgeUnit.Now), News.age(now = 1000, then = 5000))
        assertEquals(Age(5, AgeUnit.Minutes), News.age(5 * minute, 0))
        assertEquals(Age(2, AgeUnit.Hours), News.age(150 * minute, 0))
        assertEquals(Age(3, AgeUnit.Days), News.age(3 * 24 * 60 * minute + 1, 0))
        assertEquals(Age(2, AgeUnit.Weeks), News.age(15 * 24 * 60 * minute, 0))
    }
}
