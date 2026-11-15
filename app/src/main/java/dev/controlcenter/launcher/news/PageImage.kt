package dev.controlcenter.launcher.news

/**
 * The preview picture an article page declares for link previews: Open Graph, then Twitter card,
 * then `<link rel="image_src">`. Used for feeds that carry no images of their own. Works on the
 * start of the page only, since these tags live in the `<head>`.
 */
object PageImage {

    /** An https URL of the page's preview image, or null if [html] declares none. */
    fun find(html: String, pageUrl: String): String? {
        val head = html.substring(0, headEnd(html) ?: html.length)
        val candidates = HashMap<String, String>()
        for (match in META.findAll(head)) {
            val attributes = attributes(match.value)
            val key = (attributes["property"] ?: attributes["name"])?.trim()?.lowercase() ?: continue
            val content = attributes["content"]?.takeIf(String::isNotBlank) ?: continue
            if (key in META_KEYS) candidates.putIfAbsent(key, content)
        }
        for (match in LINK.findAll(head)) {
            val attributes = attributes(match.value)
            val rel = attributes["rel"]?.lowercase()?.split(WHITESPACE).orEmpty()
            val href = attributes["href"]?.takeIf(String::isNotBlank) ?: continue
            if ("image_src" in rel) candidates.putIfAbsent(IMAGE_SRC, href)
        }
        return (META_KEYS + IMAGE_SRC).firstNotNullOfOrNull { key ->
            candidates[key]?.let { resolveImage(pageUrl, decodeEntities(it)) }
        }
    }

    /**
     * True once [text] holds what [find] needs: the end of the head, or a whole og:image tag.
     * Only looks from [from] on, so a reader can call it after each chunk without rescanning.
     */
    fun enough(text: CharSequence, from: Int): Boolean {
        val start = from.coerceIn(0, text.length)
        return text.indexOf("</head", start, ignoreCase = true) >= 0 || OG_IMAGE.find(text, start) != null
    }

    private fun headEnd(html: String): Int? = html.indexOf("</head", ignoreCase = true).takeIf { it >= 0 }

    /** Attribute names (lowercased) to their raw values in one tag. */
    private fun attributes(tag: String): Map<String, String> =
        ATTRIBUTE.findAll(tag).associate { match ->
            val (name, double, single, bare) = match.destructured
            name.lowercase() to double.ifEmpty { single.ifEmpty { bare } }
        }

    /** Best first: og:image:secure_url is the https variant when a site gives both. */
    private val META_KEYS = listOf("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src")
    private const val IMAGE_SRC = "image_src"
    /** A whole tag whose property is exactly one of the og:image keys [find] uses (not og:image:width). */
    private val OG_IMAGE = Regex(
        "<meta\\b[^>]*\\sproperty\\s*=\\s*[\"']?og:image(?::secure_url|:url)?(?:[\"'\\s/][^>]*)?>",
        RegexOption.IGNORE_CASE,
    )
    private val META = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val LINK = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ATTRIBUTE = Regex("""\s([a-zA-Z_:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""")
    private val WHITESPACE = Regex("\\s+")
}
