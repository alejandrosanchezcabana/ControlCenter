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

    /** Removes the tag [name] from every app. */
    fun delete(tags: Map<String, List<String>>, name: String): Map<String, List<String>> {
        val tagId = id(name)
        return tags.mapValues { (_, names) -> names.filterNot { id(it) == tagId } }.filterValues { it.isNotEmpty() }
    }

    /**
     * The tags that at least one of the [present] apps has, each with those apps in [present]
     * order. Tags of apps that aren't installed stay saved but aren't shown.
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

    /** What an app row shows of its tags: the first one, and how many more there are. */
    data class Chip(val name: String, val more: Int)

    /**
     * The chip for an app with tags [names], leaving out [except] (the tag whose apps are open, which
     * every row there has). Null when nothing is left to show.
     */
    fun chip(names: List<String>, except: String? = null): Chip? {
        val exceptId = except?.let(::id)
        val shown = names.filterNot { id(it) == exceptId }
        return shown.firstOrNull()?.let { Chip(it, shown.size - 1) }
    }

    private fun distinct(names: List<String>): List<String> =
        names.map(::clean).filter { it.isNotEmpty() }.distinctBy(::id)
}
