package app.threefoldlauncher.wallpaper

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.threefoldlauncher.data.resilient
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

    /**
     * The id of the still home wallpaper the launcher set (a design or a photo) and how light it is down the
     * screen, so each piece of text can pick its ink (#177). Like [lightStillId], it only counts while that
     * id is still the one showing.
     */
    val stillBands: Flow<Pair<Int, WallpaperBands>?> = dataStore.data
        .resilient()
        .map { prefs ->
            val id = prefs[STILL_BANDS_ID] ?: return@map null
            WallpaperBands.decode(prefs[STILL_BANDS])?.let { id to it }
        }
        .distinctUntilChanged { a, b -> a?.first == b?.first }

    suspend fun setStillBands(id: Int, bands: WallpaperBands?) {
        try {
            dataStore.edit {
                if (bands == null) {
                    it.remove(STILL_BANDS_ID)
                    it.remove(STILL_BANDS)
                } else {
                    it[STILL_BANDS_ID] = id
                    it[STILL_BANDS] = bands.encode()
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the wallpaper bands", e)
        }
    }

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
        val STILL_BANDS_ID = intPreferencesKey("still_bands_id")
        val STILL_BANDS = stringPreferencesKey("still_bands")
        val DEFAULT = DesignWallpaper.Horizon
    }
}
