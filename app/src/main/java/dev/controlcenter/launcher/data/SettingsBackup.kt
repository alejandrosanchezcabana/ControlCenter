package dev.controlcenter.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.controlcenter.launcher.news.newsDataStore
import dev.controlcenter.launcher.scenes.favoritesDataStore
import dev.controlcenter.launcher.style.styleDataStore
import dev.controlcenter.launcher.tags.tagsDataStore
import dev.controlcenter.launcher.wallpaper.wallpaperDataStore
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Exports the settings stores to a file and restores them from one (see [Backup] for what's
 * carried). Reads the stores directly, not through `resilient()`: a backup of empty settings
 * because a read failed would be worse than an error. I/O errors reach the caller.
 */
class SettingsBackup(context: Context) {

    private val app = context.applicationContext

    private val stores: Map<String, DataStore<Preferences>> = mapOf(
        "favorites" to app.favoritesDataStore,
        "tags" to app.tagsDataStore,
        "news" to app.newsDataStore,
        "style" to app.styleDataStore,
        "wallpaper" to app.wallpaperDataStore,
    )

    /** The settings file's text, read from the stores now. */
    suspend fun exportText(now: Long = System.currentTimeMillis()): String {
        val snapshot = stores.mapValues { (_, store) ->
            store.data.first().asMap().mapKeys { (key, _) -> key.name }
        }
        return Backup.encode(snapshot, exportedAt = now)
    }

    suspend fun export(out: OutputStream, now: Long = System.currentTimeMillis()) {
        val text = exportText(now)
        withContext(Dispatchers.IO) { out.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** Reads and checks a file without changing anything. */
    suspend fun read(input: InputStream): BackupRead = withContext(Dispatchers.IO) {
        val bytes = input.readNBytes(Backup.MAX_BYTES + 1)
        if (bytes.size > Backup.MAX_BYTES) BackupRead.NotABackup else Backup.decode(bytes.toString(Charsets.UTF_8))
    }

    /**
     * Replaces the carried keys of each store in [backup] with the backup's values. Stores the file
     * doesn't have are left alone, and so are keys the file doesn't carry (like the light wallpaper id).
     * Not cancellable, so closing the sheet can't stop it halfway. Each store is written on its own,
     * so an I/O error can leave some stores restored; running it again is safe.
     */
    suspend fun restore(backup: BackupRead.Ok) = withContext(NonCancellable) {
        for ((name, values) in backup.stores) {
            val store = stores[name] ?: continue
            store.edit { prefs ->
                prefs.asMap().keys.filter { Backup.carries(name, it.name) }.forEach { prefs.removeKey(it) }
                values.forEach { (key, value) -> prefs.put(key, value) }
            }
        }
    }

    private fun MutablePreferences.removeKey(key: Preferences.Key<*>) {
        @Suppress("UNCHECKED_CAST")
        remove(key as Preferences.Key<Any>)
    }

    private fun MutablePreferences.put(key: String, value: Any) {
        when (value) {
            is String -> this[stringPreferencesKey(key)] = value
            is Int -> this[intPreferencesKey(key)] = value
            is Long -> this[longPreferencesKey(key)] = value
            is Boolean -> this[booleanPreferencesKey(key)] = value
            is Float -> this[floatPreferencesKey(key)] = value
            is Double -> this[doublePreferencesKey(key)] = value
            is Set<*> -> this[stringSetPreferencesKey(key)] = value.filterIsInstance<String>().toSet()
        }
    }
}
