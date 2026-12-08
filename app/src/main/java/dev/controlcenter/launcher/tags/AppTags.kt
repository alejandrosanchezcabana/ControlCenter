package dev.controlcenter.launcher.tags

import dev.controlcenter.launcher.apps.AppIndex

/**
 * Pure logic for app tags: which tags each app key has. A tag is matched ignoring case, accents
 * and extra spaces, so "Stocks" and "stocks " are one tag, spelled as it was first added.
 */
object AppTags {

    /** A tag and the apps that have it. */
    data class Tag(val name: String, val appKeys: List<String>) {
        val id: String get() = id(name)
    }

    const val MAX_LENGTH = 40

    private val whitespace = Regex("\\s+")

    /** Trimmed, with runs of whitespace (tabs and newlines too, which [encode] uses) as one space. */
    fun clean(name: String): String = name.replace(whitespace, " ").trim().take(MAX_LENGTH).trim()

    /** What makes two names the same tag. */
    fun id(name: String): String = AppIndex.normalize(clean(name))

    /** One line per app: its key, then its tags, separated by tabs. Unreadable lines are skipped. */
    fun decode(raw: String?): Map<String, List<String>> =
        raw.orEmpty().lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            val key = parts.first()
            val tags = distinct(parts.drop(1))
            if (key.isEmpty() || tags.isEmpty()) null else key to tags
        }.toMap()

    fun encode(tags: Map<String, List<String>>): String =
        tags.filterValues { it.isNotEmpty() }
            .entries.joinToString("\n") { (key, names) -> (listOf(key) + names).joinToString("\t") }

    /** Gives [appKey] the tag [name], spelled like an existing tag that matches it. */
    fun add(tags: Map<String, List<String>>, appKey: String, name: String): Map<String, List<String>> {
        val cleaned = clean(name)
        if (cleaned.isEmpty()) return tags
        val tagId = id(cleaned)
        val current = tags[appKey].orEmpty()
        if (current.any { id(it) == tagId }) return tags
        val spelled = tags.values.asSequence().flatten().firstOrNull { id(it) == tagId } ?: cleaned
        return tags + (appKey to current + spelled)
    }

    fun remove(tags: Map<String, List<String>>, appKey: String, name: String): Map<String, List<String>> {
        val current = tags[appKey] ?: return tags
        val tagId = id(name)
        val left = current.filterNot { id(it) == tagId }
        return if (left.isEmpty()) tags - appKey else tags + (appKey to left)
    }

    /** Drops every app whose key [matches], with its tags. */
    fun forget(tags: Map<String, List<String>>, matches: (String) -> Boolean): Map<String, List<String>> =
        tags.filterKeys { !matches(it) }

    /** Removes the tag [name] from every app. */
    fun delete(tags: Map<String, List<String>>, name: String): Map<String, List<String>> {
        val tagId = id(name)
        return tags.mapValues { (_, names) -> names.filterNot { id(it) == tagId } }.filterValues { it.isNotEmpty() }
    }

    /**
     * The tags that at least one of the [present] apps has, each with those apps in [present]
     * order. Tags of apps that aren't there (a locked profile, or uninstalled while the launcher
     * couldn't hear of it) stay saved but aren't shown.
     */
    fun group(tags: Map<String, List<String>>, present: List<String>): List<Tag> {
        val byId = LinkedHashMap<String, Pair<String, MutableList<String>>>()
        for (key in present) {
            for (name in tags[key].orEmpty()) {
                byId.getOrPut(id(name)) { name to mutableListOf() }.second += key
            }
        }
        return byId.values.map { (name, keys) -> Tag(name, keys) }
    }

    /**
     * The tags an app row shows for an app with tags [names], leaving out [except] (the tag whose
     * apps are open, which every row there has).
     */
    fun shown(names: List<String>, except: String? = null): List<String> {
        val exceptId = except?.let(::id) ?: return names
        return names.filterNot { id(it) == exceptId }
    }

    /**
     * How many tag chips of [widths] fit, in order, in [available] width with [gap] between items.
     * When some are left out, a "+N" of width [moreWidth] (N hidden) follows the last one shown and
     * must fit too. At least one shows when there are any: the label makes room for it.
     */
    fun fit(widths: List<Int>, moreWidth: (hidden: Int) -> Int, available: Int, gap: Int): Int {
        val n = widths.size
        for (k in n downTo 2) {
            val chips = widths.subList(0, k).sum() + (k - 1) * gap
            val more = if (k < n) gap + moreWidth(n - k) else 0
            if (chips + more <= available) return k
        }
        return minOf(n, 1)
    }

    private fun distinct(names: List<String>): List<String> =
        names.map(::clean).filter { it.isNotEmpty() }.distinctBy(::id)
}
