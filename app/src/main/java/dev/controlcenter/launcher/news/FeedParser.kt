package dev.controlcenter.launcher.news

import java.io.InputStream
import java.net.URI
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory

/** A feed as downloaded: its own title and its items in document order. */
data class ParsedFeed(val title: String, val items: List<FeedItem>)

/**
 * One entry. [link] is an absolute http(s) URL; [publishedAt] is epoch millis when the feed gives a
 * date; [image] is an absolute https URL of a preview picture when the feed has one.
 */
data class FeedItem(val title: String, val link: String, val publishedAt: Long?, val image: String? = null)

/**
 * Reads RSS 2.0, RSS 1.0 (RDF) and Atom. Lenient on purpose: real feeds are often slightly
 * broken, so unknown elements are skipped and items without a title or usable link are dropped.
 * A doctype with an internal subset is rejected before any entity is expanded (external DTDs are
 * never fetched), and so is anything whose root isn't rss, RDF or feed (an HTML captive portal, say),
 * so the caller keeps its old articles instead of replacing them with nothing.
 */
object FeedParser {

    fun parse(input: InputStream, feedUrl: String): ParsedFeed {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        // kxml's relaxed mode tolerates HTML entities such as &nbsp; that many feeds contain.
        val _ = runCatching { parser.setFeature(RELAXED, true) }
        parser.setInput(input, null)

        var feedTitle = ""
        val items = ArrayList<FeedItem>()
        val path = ArrayList<String>()
        var item: ItemBuilder? = null
        var itemDepth = -1
        var sawRoot = false

        while (true) {
            // nextToken, not next, so a doctype shows up as DOCDECL before any entity is expanded.
            when (parser.nextToken()) {
                XmlPullParser.END_DOCUMENT -> break
                // Only an internal subset can declare entities; a plain public doctype (old RSS
                // 0.91 feeds) is harmless, since external DTDs are never fetched.
                XmlPullParser.DOCDECL -> if (parser.text?.contains('[') != false) {
                    throw XmlPullParserException("Doctype with an internal subset not allowed in a feed")
                }
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (!sawRoot) {
                        if (name !in ROOTS) throw XmlPullParserException("Not a feed: <$name>")
                        sawRoot = true
                    }
                    val depth = path.size
                    val current = item
                    when {
                        current == null && (name == "item" || name == "entry") -> {
                            item = ItemBuilder()
                            itemDepth = depth
                            path.add(name)
                        }
                        current != null && depth == itemDepth + 1 -> {
                            readItemField(parser, current)
                        }
                        current == null && name == "title" && path.lastOrNull() in FEED_PARENTS && feedTitle.isEmpty() -> {
                            feedTitle = cleanText(readText(parser))
                        }
                        else -> path.add(name)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (path.isEmpty()) continue
                    path.removeAt(path.lastIndex)
                    val current = item
                    if (current != null && path.size == itemDepth) {
                        current.build(feedUrl)?.let(items::add)
                        item = null
                        itemDepth = -1
                    }
                }
            }
        }
        if (!sawRoot) throw XmlPullParserException("Empty document")
        return ParsedFeed(feedTitle, items)
    }

    /** Reads one direct child of an item, consuming it up to its end tag. */
    private fun readItemField(parser: XmlPullParser, item: ItemBuilder) {
        val name = parser.name
        val namespace = parser.namespace.orEmpty()
        when {
            // Not media:title, which describes the picture or video rather than the article.
            name == "title" && namespace != MEDIA -> item.title = cleanText(readText(parser))
            name == "link" && namespace == ATOM -> {
                val rel = parser.getAttributeValue(null, "rel")
                val href = parser.getAttributeValue(null, "href")
                if ((rel == null || rel == "alternate") && item.atomLink == null) item.atomLink = href
                if (rel == "enclosure" && isImage(parser.getAttributeValue(null, "type"), null, href)) item.offerImage(Rank.ENCLOSURE, href)
                readText(parser)
            }
            name == "link" -> {
                val text = readText(parser).trim()
                if (text.isNotEmpty()) item.link = text
            }
            name == "guid" -> {
                val permalink = parser.getAttributeValue(null, "isPermaLink") != "false"
                val text = readText(parser).trim()
                if (permalink) item.guid = text
            }
            name == "pubDate" || name == "published" || (name == "date" && namespace == DC) ->
                item.published = item.published ?: parseDate(readText(parser))
            name == "updated" -> item.updated = parseDate(readText(parser))
            name == "thumbnail" && namespace == MEDIA -> {
                item.offerImage(Rank.THUMBNAIL, parser.getAttributeValue(null, "url"))
                readText(parser)
            }
            // media:content may hold its own media:thumbnail; media:group holds several of both.
            name == "content" && namespace == MEDIA -> {
                val url = parser.getAttributeValue(null, "url")
                if (isImage(parser.getAttributeValue(null, "type"), parser.getAttributeValue(null, "medium"), url)) {
                    item.offerImage(Rank.MEDIA, url)
                }
                readChildren(parser, item)
            }
            name == "group" && namespace == MEDIA -> readChildren(parser, item)
            name == "enclosure" -> {
                val url = parser.getAttributeValue(null, "url")
                if (isImage(parser.getAttributeValue(null, "type"), null, url)) item.offerImage(Rank.ENCLOSURE, url)
                readText(parser)
            }
            name == "image" && namespace == ITUNES -> {
                item.offerImage(Rank.ITUNES, parser.getAttributeValue(null, "href"))
                readText(parser)
            }
            name == "description" || name == "summary" || (name == "encoded" && namespace == CONTENT) ||
                (name == "content" && namespace == ATOM) ->
                htmlImages(readText(parser, keepImages = true)).forEach { item.offerImage(Rank.HTML, it) }
            else -> readText(parser)
        }
    }

    /** Reads every child element of the current one (as item fields), up to its end tag. */
    private fun readChildren(parser: XmlPullParser, item: ItemBuilder) {
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> readItemField(parser, item)
                XmlPullParser.END_TAG, XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    /**
     * All text inside the current element, nested markup included, up to its end tag. With
     * [keepImages], inline XHTML images (Atom type="xhtml") come back as `<img src="…">` text.
     */
    private fun readText(parser: XmlPullParser, keepImages: Boolean = false): String {
        val text = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    if (keepImages && parser.name == "img") {
                        val src = parser.getAttributeValue(null, "src")
                        if (src != null) text.append("<img src=\"").append(src.replace("&", "&amp;").replace("\"", "&quot;")).append("\">")
                    }
                }
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT -> text.append(parser.text)
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return text.toString()
    }

    private class ItemBuilder {
        var title = ""
        var link: String? = null
        var atomLink: String? = null
        var guid: String? = null
        var published: Long? = null
        var updated: Long? = null
        private val images = Array(Rank.entries.size) { ArrayList<String>() }

        /**
         * Collects every candidate, by [rank]. [build] takes the first usable one of the best rank,
         * so a lazy-load `data:` placeholder or a malformed URL doesn't hide a good image after it.
         */
        fun offerImage(rank: Rank, url: String?) {
            val list = images[rank.ordinal]
            if (!url.isNullOrBlank() && list.size < MAX_IMAGE_CANDIDATES) list.add(url)
        }

        fun build(feedUrl: String): FeedItem? {
            val url = listOfNotNull(atomLink, link, guid).firstNotNullOfOrNull { resolveLink(feedUrl, it) } ?: return null
            if (title.isEmpty()) return null
            // Relative image paths are relative to the article page, not the feed.
            val image = images.firstNotNullOfOrNull { list -> list.firstNotNullOfOrNull { resolveImage(url, it) } }
            return FeedItem(title, url, published ?: updated, image)
        }
    }

    /** Where a preview image came from, best first: a thumbnail is sized for this, inline HTML is a guess. */
    private enum class Rank { THUMBNAIL, MEDIA, ENCLOSURE, ITUNES, HTML }

    /** True when a media element is a picture: by MIME type, by medium, or (neither given) by file extension. */
    private fun isImage(type: String?, medium: String?, url: String?): Boolean = when {
        type != null -> type.trim().startsWith("image/", ignoreCase = true)
        medium != null -> medium.trim().equals("image", ignoreCase = true)
        else -> url != null && IMAGE_EXTENSION.containsMatchIn(url)
    }

    private const val RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed"
    private const val ATOM = "http://www.w3.org/2005/Atom"
    private const val DC = "http://purl.org/dc/elements/1.1/"
    private const val MAX_IMAGE_CANDIDATES = 8
    private const val MEDIA = "http://search.yahoo.com/mrss/"
    private const val CONTENT = "http://purl.org/rss/1.0/modules/content/"
    private const val ITUNES = "http://www.itunes.com/dtds/podcast-1.0.dtd"
    private val IMAGE_EXTENSION = Regex("\\.(jpe?g|png|webp|gif|avif)(\\?|#|$)", RegexOption.IGNORE_CASE)
    private val FEED_PARENTS = setOf("channel", "feed")
    private val ROOTS = setOf("rss", "RDF", "feed")
}

/** [href] made absolute against [base]; null unless the result is http or https. */
internal fun resolveLink(base: String, href: String): String? {
    val resolved = runCatching { URI(base).resolve(href.trim()) }.getOrNull() ?: return null
    val scheme = resolved.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return null
    if (resolved.host.isNullOrEmpty()) return null
    return resolved.toString()
}

/**
 * An image URL made absolute against [base] and upgraded to https (cleartext is blocked for this
 * app); null if it isn't a web address.
 */
internal fun resolveImage(base: String, href: String): String? {
    val resolved = resolveLink(base, href) ?: return null
    return if (resolved.startsWith("http://", ignoreCase = true)) "https://" + resolved.substring("http://".length) else resolved
}

/**
 * The srcs of the `<img>`s in [html], in order and with entities decoded (WordPress writes `&` as
 * `&#038;`), leaving out empty ones and 1×1 tracking pixels.
 */
internal fun htmlImages(html: String): List<String> = IMG_TAG.findAll(html)
    .map { it.value }
    .filterNot { tag -> PIXEL_SIZE.containsMatchIn(tag) }
    .mapNotNull { tag -> IMG_SRC.find(tag)?.groupValues?.let { decodeEntities(it[1].ifEmpty { it[2] }) }?.takeIf(String::isNotBlank) }
    .toList()

private val IMG_TAG = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
private val IMG_SRC = Regex("\\ssrc\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE)
private val PIXEL_SIZE = Regex("\\s(?:width|height)\\s*=\\s*[\"']?[01](?:px)?[\"'\\s/>]", RegexOption.IGNORE_CASE)

/** Strips tags from (often HTML-escaped) titles, decodes the common entities and collapses whitespace. */
internal fun cleanText(raw: String): String =
    decodeEntities(raw.replace(TAG, " ")).replace(WHITESPACE, " ").trim()

/** Decodes numeric and common named HTML entities; unknown ones are left as they are. */
internal fun decodeEntities(text: String): String = ENTITY.replace(text) { match ->
    val name = match.groupValues[1]
    when {
        name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)?.let(::codePoint)
        name.startsWith("#") -> name.drop(1).toIntOrNull()?.let(::codePoint)
        else -> NAMED_ENTITIES[name]
    } ?: match.value
}

private fun codePoint(value: Int): String? =
    if (Character.isValidCodePoint(value)) String(Character.toChars(value)) else null

private val TAG = Regex("<[^>]*>")
private val ENTITY = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
private val WHITESPACE = Regex("\\s+")
private val NAMED_ENTITIES = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "ndash" to "–", "mdash" to "—", "hellip" to "…", "lsquo" to "‘", "rsquo" to "’",
    "ldquo" to "“", "rdquo" to "”",
)

/** RFC 3339 (Atom) or RFC 822 (RSS) date as epoch millis; null if it can't be read. */
internal fun parseDate(raw: String): Long? {
    val text = raw.trim().replace(WHITESPACE, " ")
    if (text.isEmpty()) return null
    val _ = runCatching { return OffsetDateTime.parse(text).toInstant().toEpochMilli() }
    val _ = runCatching { return Instant.parse(text).toEpochMilli() }
    val rfc822 = ZONE_NAME.find(text)?.let { match ->
        ZONE_OFFSETS[match.groupValues[1].uppercase()]?.let { text.replaceRange(match.groups[1]!!.range, it) }
    } ?: text
    val _ = runCatching { return ZonedDateTime.parse(rfc822, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
    return null
}

private val ZONE_NAME = Regex("\\s([A-Za-z]{1,4})$")
private val ZONE_OFFSETS = mapOf(
    "UT" to "+0000", "UTC" to "+0000", "Z" to "+0000",
    "EST" to "-0500", "EDT" to "-0400", "CST" to "-0600", "CDT" to "-0500",
    "MST" to "-0700", "MDT" to "-0600", "PST" to "-0800", "PDT" to "-0700",
    "CET" to "+0100", "CEST" to "+0200",
)
