package dev.controlcenter.launcher.style

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.styleDataStore by preferencesDataStore(name = "style")

class StyleStore(context: Context) {

    private val dataStore = context.applicationContext.styleDataStore

    val settings: Flow<StyleSettings> = dataStore.data.map { prefs ->
        StyleSettings(
            clock = enumOrDefault(prefs[CLOCK], ClockStyle.Classic),
            look = enumOrDefault(prefs[LOOK], LookStyle.Default),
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
