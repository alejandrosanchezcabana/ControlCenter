package dev.controlcenter.launcher.widgets

import dev.controlcenter.launcher.apps.AppIndex

/** Pure filtering for the widget picker. No Android types. */
object WidgetSearch {

    /**
     * Items whose widget label or app label contains [query], ignoring case and accents,
     * in their original order. A blank query keeps everything.
     */
    fun <T> filter(items: List<T>, query: String, appLabel: (T) -> String, label: (T) -> String): List<T> {
        val q = AppIndex.normalize(query.trim())
        if (q.isEmpty()) return items
        return items.filter { AppIndex.normalize(label(it)).contains(q) || AppIndex.normalize(appLabel(it)).contains(q) }
    }
}
