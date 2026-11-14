package dev.controlcenter.launcher.favorites

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.favoritesDataStore by preferencesDataStore(name = "favorites")

/** Ordered list of favorite app keys (see [dev.controlcenter.launcher.apps.AppInfo.key]). */
class FavoritesStore(context: Context) {

    private val dataStore = context.applicationContext.favoritesDataStore

    val keys: Flow<List<String>> = dataStore.data.map { prefs ->
        prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()
    }

    suspend fun toggle(key: String) = update { keys ->
        if (key in keys) keys - key else keys + key
    }

    /** Moves [key] by [delta] places (negative = up), clamped to the list bounds. */
    suspend fun move(key: String, delta: Int) = update { keys ->
        val from = keys.indexOf(key)
        if (from < 0) return@update keys
        val to = (from + delta).coerceIn(0, keys.lastIndex)
        keys.toMutableList().apply { add(to, removeAt(from)) }
    }

    private suspend fun update(transform: (List<String>) -> List<String>) {
        dataStore.edit { prefs ->
            val current = prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()
            prefs[KEY] = transform(current).joinToString(SEPARATOR)
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("keys")
        const val SEPARATOR = "\n"
    }
}
