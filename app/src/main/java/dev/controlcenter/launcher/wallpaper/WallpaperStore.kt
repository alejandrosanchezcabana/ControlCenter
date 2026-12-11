package dev.controlcenter.launcher.wallpaper

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal val Context.wallpaperDataStore by preferencesDataStore(
    name = "wallpaper",
    // A corrupt file just resets the design; the wallpaper must still draw.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** The design the theme-following live wallpaper shows, and which still wallpaper the launcher knows is light. */
class WallpaperStore(context: Context) {

    private val dataStore = context.applicationContext.wallpaperDataStore

    val themeDesign: Flow<DesignWallpaper> = dataStore.data
        .resilient()
        .map { prefs -> DesignWallpaper.entries.firstOrNull { it.name == prefs[THEME_DESIGN] } ?: DEFAULT }
        .distinctUntilChanged()

    /**
     * The id (from [android.app.WallpaperManager.getWallpaperId]) of a light design version the launcher set
     * as the home wallpaper, or null. Android's own guess at whether a picture suits dark text can miss
     * a pale design, so the launcher trusts what it drew while that wallpaper is still the one showing.
     */
    val lightStillId: Flow<Int?> = dataStore.data
        .resilient()
        .map { it[LIGHT_STILL_ID] }
        .distinctUntilChanged()

    suspend fun setLightStillId(id: Int?) {
        try {
            dataStore.edit { if (id == null) it.remove(LIGHT_STILL_ID) else it[LIGHT_STILL_ID] = id }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the wallpaper id", e)
        }
    }

    /** Returns whether it was saved. */
    suspend fun setThemeDesign(design: DesignWallpaper): Boolean = try {
        dataStore.edit { it[THEME_DESIGN] = design.name }
        true
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't save the wallpaper design", e)
        false
    }

    private companion object {
        const val TAG = "WallpaperStore"
        val THEME_DESIGN = stringPreferencesKey("theme_design")
        val LIGHT_STILL_ID = intPreferencesKey("light_still_id")
        val DEFAULT = DesignWallpaper.Horizon
    }
}
