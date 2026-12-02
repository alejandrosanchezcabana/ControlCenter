package dev.controlcenter.launcher.home

import dev.controlcenter.launcher.apps.AppInfo
import dev.controlcenter.launcher.tags.AppTags

/** A row in the all-apps list or the search results: an app, or a tag that opens its apps. */
sealed interface ListEntry {
    val label: String

    /** Unique across both kinds, for list keys. */
    val key: String

    data class App(val app: AppInfo) : ListEntry {
        override val label: String get() = app.label
        override val key: String get() = app.key
    }

    data class Tag(val name: String, val apps: List<AppInfo>) : ListEntry {
        override val label: String get() = name
        val id: String get() = AppTags.id(name)

        // App keys start with a user serial, so they never start with "tag:".
        override val key: String get() = "tag:$id"
    }
}
