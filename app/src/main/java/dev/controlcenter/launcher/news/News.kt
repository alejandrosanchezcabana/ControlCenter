package dev.controlcenter.launcher.news

import java.net.URI
import org.json.JSONArray
import org.json.JSONObject

/**
 * One article on the News page. [image] is an https URL of its preview picture, from the feed or
 * else from the article page; [pageChecked] is true once the page has been looked at for one
 * (whether or not that worked: a page is only tried once).
 */
data class Article(
    val feedUrl: String,
    val source: String,
    val title: String,
    val link: String,
    val publishedAt: Long,
    val image: String? = null,
    val pageChecked: Boolean = false,
)

/**
 * What we last know about one feed. [failed] is true when the most recent refresh couldn't load
 * it; the previous [articles] stay so a flaky feed doesn't empty the page.
 */
data class FeedSnapshot(
    val url: String,
    val title: String,
    val articles: List<Article>,
    val fetchedAt: Long,
    val failed: Boolean,
)

enum class AgeUnit { Now, Minutes, Hours, Days, Weeks }

data class Age(val value: Int, val unit: AgeUnit)

/** Pure news logic: merging refresh results, building the timeline, feed URL rules, cache format. */
object News {

    const val MAX_PER_FEED = 40
    const val MAX_TIMELINE = 200

    /**
     * The snapshot after a refresh of [url]: [parsed] when it loaded, otherwise [old] marked failed.
     * Undated items keep the time they were first seen, so they don't jump to the top every refresh.
     */
    fun update(url: String, old: FeedSnapshot?, parsed: ParsedFeed?, now: Long): FeedSnapshot {
        if (parsed == null) {
            return old?.copy(failed = true) ?: FeedSnapshot(url, "", emptyList(), fetchedAt = 0, failed = true)
        }
        // Shipped feeds use their short catalog name ("CNBC", not "US Top News and Analysis").
        val source = FeedList.catalogEntry(url)?.name
            ?: parsed.title.ifEmpty { old?.title.orEmpty() }.ifEmpty { hostOf(url) }
        val seen = old?.articles?.associateBy { it.link }.orEmpty()
        val articles = parsed.items
            .distinctBy { it.link }
            .take(MAX_PER_FEED)
            .map { item ->
                val before = seen[item.link]
                // An image found on the article page earlier is kept, so the page isn't fetched again.
                val fromPage = item.image == null && before?.pageChecked == true
                Article(
                    url,
                    source,
                    item.title,
                    item.link,
                    item.publishedAt ?: before?.publishedAt ?: now,
                    if (fromPage) before.image else item.image,
                    pageChecked = fromPage,
                )
            }
        return FeedSnapshot(url, source, articles, fetchedAt = now, failed = false)
    }

    /** When any feed last loaded, or null if none ever has (a failed refresh keeps the older time). */
    fun lastLoaded(snapshots: List<FeedSnapshot>): Long? =
        snapshots.maxOfOrNull { it.fetchedAt }?.takeIf { it > 0 }

    /** Articles from the feeds in [feeds], newest first, each link once (the first feed listed wins). */
    fun timeline(feeds: List<String>, snapshots: List<FeedSnapshot>): List<Article> {
        val byUrl = snapshots.associateBy { it.url }
        return feeds
            .flatMap { byUrl[it]?.articles.orEmpty() }
            .distinctBy { it.link }
            .sortedByDescending { it.publishedAt }
            .take(MAX_TIMELINE)
    }

    /**
     * Links of articles that have no image and whose page hasn't been looked at yet, newest first,
     * at most [limit] of them.
     */
    fun pageLookups(snapshots: List<FeedSnapshot>, limit: Int): List<String> = snapshots
        .flatMap { it.articles }
        .filter { it.image == null && !it.pageChecked }
        .sortedByDescending { it.publishedAt }
        .map { it.link }
        .distinct()
        .take(limit)

    /** [snapshots] with the page lookups in [found] (link to the image, or null for none) applied. */
    fun withPageImages(snapshots: List<FeedSnapshot>, found: Map<String, String?>): List<FeedSnapshot> =
        if (found.isEmpty()) {
            snapshots
        } else {
            snapshots.map { snapshot ->
                snapshot.copy(
                    articles = snapshot.articles.map { article ->
                        if (article.link in found) {
                            article.copy(image = article.image ?: found[article.link], pageChecked = true)
                        } else {
                            article
                        }
                    },
                )
            }
        }

    /**
     * A typed feed address made usable, or null if it can't be one. Adds https:// when there's no
     * scheme and upgrades http:// (cleartext is blocked for this app).
     */
    fun normalizeFeedUrl(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.any(Char::isWhitespace)) return null
        val withScheme = when {
            text.startsWith("https://", ignoreCase = true) -> text
            text.startsWith("http://", ignoreCase = true) -> "https://" + text.substring("http://".length)
            "://" in text -> return null
            else -> "https://$text"
        }
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        if ('.' !in host) return null
        return uri.toString()
    }

    /** How long ago [then] was, in the largest whole unit; future times count as now. */
    fun age(now: Long, then: Long): Age {
        val minutes = (now - then).coerceAtLeast(0) / 60_000
        return when {
            minutes < 1 -> Age(0, AgeUnit.Now)
            minutes < 60 -> Age(minutes.toInt(), AgeUnit.Minutes)
            minutes < 24 * 60 -> Age((minutes / 60).toInt(), AgeUnit.Hours)
            minutes < 7 * 24 * 60 -> Age((minutes / (24 * 60)).toInt(), AgeUnit.Days)
            else -> Age((minutes / (7 * 24 * 60)).toInt(), AgeUnit.Weeks)
        }
    }

    /** Short name for a feed without a title: its host without "www.". */
    fun hostOf(url: String): String =
        runCatching { URI(url).host }.getOrNull()?.removePrefix("www.") ?: url

    fun encode(snapshots: List<FeedSnapshot>): String {
        val feeds = JSONArray()
        for (snapshot in snapshots) {
            val articles = JSONArray()
            for (article in snapshot.articles) {
                articles.put(
                    JSONObject()
                        .put("title", article.title)
                        .put("link", article.link)
                        .put("at", article.publishedAt)
                        .apply {
                            article.image?.let { put("image", it) }
                            if (article.pageChecked) put("pageChecked", true)
                        },
                )
            }
            feeds.put(
                JSONObject()
                    .put("url", snapshot.url)
                    .put("title", snapshot.title)
                    .put("fetchedAt", snapshot.fetchedAt)
                    .put("failed", snapshot.failed)
                    .put("articles", articles),
            )
        }
        return JSONObject().put("version", CACHE_VERSION).put("feeds", feeds).toString()
    }

    /** The cache file's contents; anything unreadable yields an empty list rather than an error. */
    fun decode(text: String): List<FeedSnapshot> = runCatching {
        val root = JSONObject(text)
        if (root.optInt("version") != CACHE_VERSION) return emptyList()
        val feeds = root.getJSONArray("feeds")
        (0 until feeds.length()).map { i ->
            val feed = feeds.getJSONObject(i)
            val url = feed.getString("url")
            val title = feed.optString("title")
            val articles = feed.getJSONArray("articles")
            FeedSnapshot(
                url = url,
                title = title,
                articles = (0 until articles.length()).map { j ->
                    val article = articles.getJSONObject(j)
                    Article(
                        url,
                        title.ifEmpty { hostOf(url) },
                        article.getString("title"),
                        article.getString("link"),
                        article.getLong("at"),
                        // Absent in caches written before images were kept; the next refresh fills it in.
                        article.optString("image").ifEmpty { null },
                        article.optBoolean("pageChecked"),
                    )
                },
                fetchedAt = feed.optLong("fetchedAt"),
                failed = feed.optBoolean("failed"),
            )
        }
    }.getOrDefault(emptyList())

    private const val CACHE_VERSION = 1
}
