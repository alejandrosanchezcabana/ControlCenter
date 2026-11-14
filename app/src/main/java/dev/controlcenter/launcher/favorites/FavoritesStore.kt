package dev.controlcenter.launcher.favorites

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.favoritesDataStore by preferencesDataStore(
    name = "favorites",
    // A corrupt file loses the favorites but the launcher still starts.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Ordered list of favorite app keys (see [dev.controlcenter.launcher.apps.AppInfo.key]). */
class FavoritesStore(context: Context) {

    private val dataStore = context.applicationContext.favoritesDataStore

    val keys: Flow<List<String>> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList() }

    suspend fun toggle(key: String) = update { FavoritesOrder.toggle(it, key) }

    /** See [FavoritesOrder.move]. */
    suspend fun move(key: String, delta: Int, visible: Set<String>) =
        update { FavoritesOrder.move(it, key, delta, visible) }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun update(transform: (List<String>) -> List<String>) {
        try {
            dataStore.edit { prefs ->
                val current = prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()
                prefs[KEY] = transform(current).joinToString(SEPARATOR)
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save favorites", e)
        }
    }

    private companion object {
        const val TAG = "FavoritesStore"
        val KEY = stringPreferencesKey("keys")
        const val SEPARATOR = "\n"
    }
}
