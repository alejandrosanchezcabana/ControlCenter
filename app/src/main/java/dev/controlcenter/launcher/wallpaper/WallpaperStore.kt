package dev.controlcenter.launcher.wallpaper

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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.wallpaperDataStore by preferencesDataStore(
    name = "wallpaper",
    // A corrupt file just resets the design; the wallpaper must still draw.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** The design the theme-following live wallpaper shows. */
class WallpaperStore(context: Context) {

    private val dataStore = context.applicationContext.wallpaperDataStore

    val themeDesign: Flow<DesignWallpaper> = dataStore.data
        .resilient()
        .map { prefs -> DesignWallpaper.entries.firstOrNull { it.name == prefs[THEME_DESIGN] } ?: DEFAULT }
        .distinctUntilChanged()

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
        val DEFAULT = DesignWallpaper.Horizon
    }
}
