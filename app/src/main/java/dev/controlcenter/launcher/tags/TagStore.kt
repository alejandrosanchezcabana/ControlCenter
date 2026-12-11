package dev.controlcenter.launcher.tags

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.tagsDataStore by preferencesDataStore(
    name = "tags",
    // A corrupt file loses the tags but the launcher still starts.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Each app's tags, by app key (see [dev.controlcenter.launcher.apps.AppInfo.key]). */
class TagStore(context: Context) {

    private val dataStore = context.applicationContext.tagsDataStore

    val tags: Flow<Map<String, List<String>>> = dataStore.data
        .resilient()
        .map { prefs -> AppTags.decode(prefs[KEY]) }

    suspend fun add(appKey: String, name: String) = update { AppTags.add(it, appKey, name) }

    suspend fun remove(appKey: String, name: String) = update { AppTags.remove(it, appKey, name) }

    suspend fun delete(name: String) = update { AppTags.delete(it, name) }

    /** Drops the apps whose keys [matches], with their tags. */
    suspend fun forget(matches: (String) -> Boolean) = update { AppTags.forget(it, matches) }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun update(transform: (Map<String, List<String>>) -> Map<String, List<String>>) {
        try {
            dataStore.edit { prefs -> prefs[KEY] = AppTags.encode(transform(AppTags.decode(prefs[KEY]))) }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save tags", e)
        }
    }

    private companion object {
        const val TAG = "TagStore"
        val KEY = stringPreferencesKey("tags")
    }
}
