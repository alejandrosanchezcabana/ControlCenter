package dev.controlcenter.launcher.scenes

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// The only delegate for this file: two DataStores on one file throw.
internal val Context.favoritesDataStore by preferencesDataStore(
    name = "favorites",
    // A corrupt file loses the favorites but the launcher still starts.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** What's saved: the groups and the manual override, if any. */
data class StoredScenes(val config: SceneConfig, val override: SceneOverride?)

/**
 * Favorites and scenes. Before the first edit, the old favorites list (`keys`) is shown as the
 * Always group without being saved, so a read error can never save an empty list over it. `keys`
 * itself is left in place, so an older build still finds its favorites.
 */
class SceneStore(context: Context) {

    private val dataStore = context.applicationContext.favoritesDataStore

    val stored: Flow<StoredScenes> = dataStore.data
        .resilient()
        .map { prefs -> StoredScenes(config(prefs), prefs[OVERRIDE]?.let(Scenes::decodeOverride)) }

    /** Applies [transform] to the saved config, and [overrideChange] to the override, in one transaction. */
    suspend fun edit(
        overrideChange: (SceneOverride?) -> SceneOverride? = { it },
        transform: (SceneConfig) -> SceneConfig,
    ) = write { prefs -> applyEdit(prefs, overrideChange, transform) }

    private fun applyEdit(
        prefs: MutablePreferences,
        overrideChange: (SceneOverride?) -> SceneOverride?,
        transform: (SceneConfig) -> SceneConfig,
    ) {
        val raw = prefs[SCENES]
        // A value this build can't read (from a newer build) is kept once, never overwritten.
        if (raw != null && Scenes.decode(raw) == null && prefs[UNREADABLE] == null) prefs[UNREADABLE] = raw
        prefs[SCENES] = Scenes.encode(transform(config(prefs)))
        setOverride(prefs, overrideChange(prefs[OVERRIDE]?.let(Scenes::decodeOverride)))
    }

    /** Drops the apps whose keys [matches] from every group; saves nothing if none were there. */
    suspend fun forget(matches: (String) -> Boolean) = write { prefs ->
        val config = config(prefs)
        val pruned = Scenes.forget(config, matches)
        if (pruned != config) applyEdit(prefs, { it }) { pruned }
    }

    suspend fun setOverride(override: SceneOverride?) = write { setOverride(it, override) }

    /** Sets [new] only if the saved override is still [expected], so a pick made meanwhile is kept. */
    suspend fun replaceOverride(expected: SceneOverride, new: SceneOverride?) = write { prefs ->
        if (prefs[OVERRIDE]?.let(Scenes::decodeOverride) == expected) setOverride(prefs, new)
    }

    private fun setOverride(prefs: MutablePreferences, override: SceneOverride?) {
        if (override == null) prefs.remove(OVERRIDE) else prefs[OVERRIDE] = Scenes.encodeOverride(override)
    }

    private fun config(prefs: Preferences): SceneConfig =
        prefs[SCENES]?.let(Scenes::decode)
            ?: Scenes.migrate(prefs[OLD_KEYS]?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty())

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun write(block: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(block)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save favorites", e)
        }
    }

    private companion object {
        const val TAG = "SceneStore"
        /** The favorites list from before scenes, one key per line. */
        val OLD_KEYS = stringPreferencesKey("keys")
        val SCENES = stringPreferencesKey("scenes")
        val UNREADABLE = stringPreferencesKey("scenes_unreadable")
        val OVERRIDE = stringPreferencesKey("scene_override")
        const val SEPARATOR = "\n"
    }
}
