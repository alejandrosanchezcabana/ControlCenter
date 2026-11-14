package dev.controlcenter.launcher.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.controlcenter.launcher.data.resilient
import java.io.IOException
import java.text.Collator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetsDataStore by preferencesDataStore(
    name = "widgets",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** A widget the user can add, for the picker. */
data class WidgetOption(val appLabel: String, val label: String, val info: AppWidgetProviderInfo)

/** Hosted widgets: the system host, which ids sit in which stack, and the providers to add from. */
class WidgetRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.widgetsDataStore
    private val manager = AppWidgetManager.getInstance(appContext)
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)

    val host = LauncherWidgetHost(appContext)

    val stacks: Flow<Map<WidgetStack, List<Int>>> = dataStore.data
        .resilient()
        .map { prefs -> WidgetStack.entries.associateWith { WidgetIds.parse(prefs[key(it)]) } }

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** Installed widget providers across profiles, by app then widget name. */
    fun options(): List<WidgetOption> {
        val pm = appContext.packageManager
        val collator = Collator.getInstance()
        return launcherApps.profiles
            .flatMap { manager.getInstalledProvidersForProfile(it) }
            .map { info ->
                val appLabel = runCatching { pm.getApplicationLabel(info.activityInfo.applicationInfo).toString() }
                    .getOrDefault(info.provider.packageName)
                WidgetOption(appLabel, info.loadLabel(pm), info)
            }
            .sortedWith(compareBy<WidgetOption, String>(collator) { it.appLabel }.thenBy(collator) { it.label })
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    /** True if bound without asking; false means the system bind dialog is needed. */
    fun bindIfAllowed(id: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)

    /** Configuration may only be skipped when the widget is optional *and* reconfigurable. */
    fun needsConfiguration(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        val features = info.widgetFeatures
        val optional = features and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        val reconfigurable = features and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
        return !(optional && reconfigurable)
    }

    suspend fun add(stack: WidgetStack, id: Int) = save { prefs ->
        prefs[key(stack)] = WidgetIds.format(WidgetIds.add(WidgetIds.parse(prefs[key(stack)]), id))
    }

    suspend fun remove(stack: WidgetStack, id: Int) {
        save { prefs ->
            prefs[key(stack)] = WidgetIds.format(WidgetIds.remove(WidgetIds.parse(prefs[key(stack)]), id))
        }
        host.deleteAppWidgetId(id)
    }

    /** Frees an id that never made it into a stack (bind or configure cancelled). */
    fun discard(id: Int) = host.deleteAppWidgetId(id)

    /**
     * Frees ids the host still holds but no stack uses, e.g. after the app died mid-add.
     * Reads storage strictly: on a read error nothing is deleted, since an empty fallback
     * would make every widget look orphaned. [keep] protects an add still in progress.
     */
    suspend fun deleteOrphans(keep: Int?) {
        val stored = try {
            dataStore.data.first()
        } catch (e: IOException) {
            Log.w(TAG, "Skipping widget cleanup, storage unreadable", e)
            return
        }
        val stacks = WidgetStack.entries.map { WidgetIds.parse(stored[key(it)]) }
        WidgetIds.orphans(host.appWidgetIds, stacks)
            .filter { it != keep }
            .forEach(host::deleteAppWidgetId)
    }

    private suspend fun save(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            dataStore.edit(change)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save widgets", e)
        }
    }

    private fun key(stack: WidgetStack) = stringPreferencesKey("stack_${stack.id}")

    private companion object {
        const val TAG = "WidgetRepository"
    }
}
