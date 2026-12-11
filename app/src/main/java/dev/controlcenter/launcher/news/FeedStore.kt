package dev.controlcenter.launcher.news

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.newsDataStore by preferencesDataStore(
    name = "news",
    // A corrupt file brings back the default feeds but the launcher still starts.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Ordered feeds with their on/off state; see [FeedList.resolve] for defaults and catalog additions. */
class FeedStore(context: Context) {

    private val dataStore = context.applicationContext.newsDataStore

    val feeds: Flow<List<FeedEntry>> = dataStore.data.resilient().map(::read)

    suspend fun add(url: String) = update { FeedList.add(it, url) }

    suspend fun remove(url: String) = update { FeedList.remove(it, url) }

    suspend fun move(url: String, delta: Int) = update { FeedList.move(it, url, delta) }

    suspend fun setEnabled(url: String, enabled: Boolean) = update { FeedList.setEnabled(it, url, enabled) }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun update(transform: (List<FeedEntry>) -> List<FeedEntry>) {
        try {
            dataStore.edit { prefs ->
                val entries = transform(read(prefs))
                prefs[KEY] = entries.joinToString(SEPARATOR) { it.url }
                prefs[DISABLED] = entries.filter { !it.enabled }.joinToString(SEPARATOR) { it.url }
                prefs[CATALOG_VERSION] = FeedList.CATALOG_VERSION
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save feeds", e)
        }
    }

    private fun read(prefs: Preferences): List<FeedEntry> = FeedList.resolve(
        saved = prefs[KEY]?.splitLines(),
        disabled = prefs[DISABLED]?.splitLines()?.toSet().orEmpty(),
        savedVersion = prefs[CATALOG_VERSION] ?: 0,
    )

    private fun String.splitLines(): List<String> = split(SEPARATOR).filter { it.isNotEmpty() }

    private companion object {
        const val TAG = "FeedStore"
        val KEY = stringPreferencesKey("feeds")
        val DISABLED = stringPreferencesKey("disabled")
        val CATALOG_VERSION = intPreferencesKey("catalog_version")
        const val SEPARATOR = "\n"
    }
}
