package dev.controlcenter.launcher.news

import dev.controlcenter.launcher.favorites.FavoritesOrder

enum class FeedCategory { Tech, Finance, World, Science, Other }

/**
 * A shipped feed. [on] decides whether it starts switched on; [since] is the catalog version
 * that added it, so feeds added later still reach a list that was saved before them.
 */
data class CatalogFeed(val url: String, val name: String, val category: FeedCategory, val on: Boolean, val since: Int)

/** One configured feed. Off feeds stay in the list but aren't downloaded or shown. */
data class FeedEntry(val url: String, val enabled: Boolean)

/** Pure rules for the feed list: the catalog, what a saved list resolves to, and edits. */
object FeedList {

    /** Bump when adding catalog entries, and give them `since` = the new version. */
    const val CATALOG_VERSION = 1

    val CATALOG = listOf(
        // Issue #6: the original defaults, on.
        CatalogFeed("https://www.theverge.com/rss/index.xml", "The Verge", FeedCategory.Tech, on = true, since = 0),
        CatalogFeed("https://feeds.arstechnica.com/arstechnica/index", "Ars Technica", FeedCategory.Tech, on = true, since = 0),
        CatalogFeed("https://hnrss.org/frontpage", "Hacker News", FeedCategory.Tech, on = true, since = 0),
        CatalogFeed("https://www.androidpolice.com/feed/", "Android Police", FeedCategory.Tech, on = true, since = 0),
        // Issue #35: extras, off until switched on.
        CatalogFeed("https://9to5google.com/feed/", "9to5Google", FeedCategory.Tech, on = false, since = 1),
        CatalogFeed("https://www.sammobile.com/feed/", "SamMobile", FeedCategory.Tech, on = false, since = 1),
        CatalogFeed("https://techcrunch.com/feed/", "TechCrunch", FeedCategory.Tech, on = false, since = 1),
        CatalogFeed("https://www.engadget.com/rss.xml", "Engadget", FeedCategory.Tech, on = false, since = 1),
        CatalogFeed(
            "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114",
            "CNBC", FeedCategory.Finance, on = false, since = 1,
        ),
        CatalogFeed("https://feeds.content.dowjones.io/public/rss/mw_topstories", "MarketWatch", FeedCategory.Finance, on = false, since = 1),
        CatalogFeed("https://www.ft.com/rss/home", "Financial Times", FeedCategory.Finance, on = false, since = 1),
        CatalogFeed("https://e00-expansion.uecdn.es/rss/portada.xml", "Expansión", FeedCategory.Finance, on = false, since = 1),
        CatalogFeed("https://feeds.bbci.co.uk/news/world/rss.xml", "BBC World", FeedCategory.World, on = false, since = 1),
        CatalogFeed("https://www.theguardian.com/world/rss", "The Guardian", FeedCategory.World, on = false, since = 1),
        CatalogFeed("https://rss.nytimes.com/services/xml/rss/nyt/World.xml", "New York Times", FeedCategory.World, on = false, since = 1),
        CatalogFeed("https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada", "El País", FeedCategory.World, on = false, since = 1),
        CatalogFeed("https://www.eldiario.es/rss/", "elDiario.es", FeedCategory.World, on = false, since = 1),
        CatalogFeed("https://www.quantamagazine.org/feed/", "Quanta Magazine", FeedCategory.Science, on = false, since = 1),
    )

    private val byUrl = CATALOG.associateBy { it.url }

    fun catalogEntry(url: String): CatalogFeed? = byUrl[url]

    fun category(url: String): FeedCategory = byUrl[url]?.category ?: FeedCategory.Other

    /**
     * The feed list from what's stored. Nothing saved yet: the whole catalog, each on or off as
     * shipped. Saved before some catalog entries existed ([savedVersion] older than their `since`):
     * those are appended, off, unless already in the list. Removed catalog feeds don't come back,
     * because every save stores the current [CATALOG_VERSION].
     */
    fun resolve(saved: List<String>?, disabled: Set<String>, savedVersion: Int): List<FeedEntry> {
        if (saved == null) return CATALOG.map { FeedEntry(it.url, it.on) }
        val present = saved.toSet()
        val added = CATALOG.filter { it.since > savedVersion && it.url !in present }.map { FeedEntry(it.url, false) }
        return saved.distinct().map { FeedEntry(it, it !in disabled) } + added
    }

    /** Adds [url] switched on, or switches it on if it's already listed. */
    fun add(entries: List<FeedEntry>, url: String): List<FeedEntry> =
        if (entries.any { it.url == url }) setEnabled(entries, url, true) else entries + FeedEntry(url, true)

    fun remove(entries: List<FeedEntry>, url: String): List<FeedEntry> = entries.filter { it.url != url }

    fun setEnabled(entries: List<FeedEntry>, url: String, enabled: Boolean): List<FeedEntry> =
        entries.map { if (it.url == url) it.copy(enabled = enabled) else it }

    /** Moves [url] by [delta] among the feeds that are on (or off) like it, as the sheet groups them. */
    fun move(entries: List<FeedEntry>, url: String, delta: Int): List<FeedEntry> {
        val entry = entries.firstOrNull { it.url == url } ?: return entries
        val peers = entries.filter { it.enabled == entry.enabled }.mapTo(HashSet()) { it.url }
        val order = FavoritesOrder.move(entries.map { it.url }, url, delta, peers)
        val enabled = entries.associate { it.url to it.enabled }
        return order.map { FeedEntry(it, enabled.getValue(it)) }
    }
}
