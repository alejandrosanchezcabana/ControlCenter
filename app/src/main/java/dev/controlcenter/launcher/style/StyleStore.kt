package dev.controlcenter.launcher.style

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.styleDataStore by preferencesDataStore(
    name = "style",
    // A corrupt file just resets the style; a launcher must still start.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class StyleStore(context: Context) {

    private val dataStore = context.applicationContext.styleDataStore

    val settings: Flow<StyleSettings> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            StyleSettings(
                clock = enumOrDefault(prefs[CLOCK], ClockStyle.Industrial),
                look = enumOrDefault(prefs[LOOK], LookStyle.Industrial),
            )
        }

    suspend fun setClock(style: ClockStyle) {
        dataStore.edit { it[CLOCK] = style.name }
    }

    suspend fun setLook(style: LookStyle) {
        dataStore.edit { it[LOOK] = style.name }
    }

    private companion object {
        val CLOCK = stringPreferencesKey("clock")
        val LOOK = stringPreferencesKey("look")
    }
}
