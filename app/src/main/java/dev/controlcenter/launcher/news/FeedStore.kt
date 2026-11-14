package dev.controlcenter.launcher.news

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import dev.controlcenter.launcher.favorites.FavoritesOrder
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.newsDataStore by preferencesDataStore(
    name = "news",
    // A corrupt file brings back the default feeds but the launcher still starts.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Ordered feed URLs. Never saved yet means [News.DEFAULT_FEEDS]; an empty saved list stays empty. */
class FeedStore(context: Context) {

    private val dataStore = context.applicationContext.newsDataStore

    val urls: Flow<List<String>> = dataStore.data.resilient().map(::read)

    suspend fun add(url: String) = update { if (url in it) it else it + url }

    suspend fun remove(url: String) = update { it - url }

    suspend fun move(url: String, delta: Int) = update { FavoritesOrder.move(it, url, delta, it.toSet()) }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun update(transform: (List<String>) -> List<String>) {
        try {
            dataStore.edit { prefs -> prefs[KEY] = transform(read(prefs)).joinToString(SEPARATOR) }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save feeds", e)
        }
    }

    private fun read(prefs: Preferences): List<String> =
        prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: News.DEFAULT_FEEDS

    private companion object {
        const val TAG = "FeedStore"
        val KEY = stringPreferencesKey("feeds")
        const val SEPARATOR = "\n"
    }
}
