package dev.controlcenter.launcher.apps

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Pure sorting, sectioning and search logic for the app list. No Android types. */
object AppIndex {

    /** Section for labels that don't start with a Latin letter (digits, symbols, other scripts). */
    const val OTHER = '#'

    /** Letters shown on the A-Z rail, in list order. */
    val RAIL: List<Char> = listOf(OTHER) + ('A'..'Z')

    private val diacritics = Regex("\\p{Mn}+")
    private val wordSeparator = Regex("[^\\p{L}\\p{N}]+")

    /** Lowercase, accent-free form used for sectioning and matching ("Ñandú" -> "nandu"). */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase(Locale.ROOT)

    fun sectionOf(label: String): Char {
        val first = normalize(label.trim()).firstOrNull()?.uppercaseChar() ?: return OTHER
        return if (first in 'A'..'Z') first else OTHER
    }

    /**
     * Sorts by rail section first, then by locale-aware label order, so every
     * section is one contiguous run in the list.
     */
    fun <T> sort(items: List<T>, label: (T) -> String, collator: Collator = Collator.getInstance()): List<T> {
        val bySection = compareBy<T> { RAIL.indexOf(sectionOf(label(it))) }
        return items.sortedWith(bySection.thenComparator { a, b -> collator.compare(label(a), label(b)) })
    }

    /** Groups an already [sort]ed list into (letter, items) sections, in order. */
    fun <T> sections(sorted: List<T>, label: (T) -> String): List<Pair<Char, List<T>>> =
        sorted.groupBy { sectionOf(label(it)) }.toList()

    /**
     * The section to show when [target] is touched on the rail: [target] itself if it has
     * apps, else the next section after it, else the last one.
     */
    fun nearestSection(available: List<Char>, target: Char): Char? {
        if (available.isEmpty()) return null
        val targetRank = RAIL.indexOf(target)
        return available.firstOrNull { RAIL.indexOf(it) >= targetRank } ?: available.last()
    }

    /**
     * Matches [query] against labels, ignoring case and accents. Labels starting with the
     * query come first, then labels with a word starting with it, then any other match, then
     * items with an [aliases] entry (such as a tag) that has a word starting with it.
     * Order within each group follows [items].
     */
    fun <T> search(
        items: List<T>,
        query: String,
        aliases: (T) -> List<String> = { emptyList() },
        label: (T) -> String,
    ): List<T> {
        val q = normalize(query.trim())
        if (q.isEmpty()) return emptyList()
        fun hasWord(text: String) = text.split(wordSeparator).any { it.startsWith(q) }
        return items
            .mapNotNull { item ->
                val name = normalize(label(item))
                val rank = when {
                    name.startsWith(q) -> 0
                    hasWord(name) -> 1
                    name.contains(q) -> 2
                    aliases(item).any { hasWord(normalize(it)) } -> 3
                    else -> return@mapNotNull null
                }
                rank to item
            }
            .sortedBy { it.first }
            .map { it.second }
    }
}
