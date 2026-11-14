package dev.controlcenter.launcher.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dev.controlcenter.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** One of an app's shortcuts, ready for the long-press menu. */
class AppShortcut(val label: String, val icon: ImageBitmap?, internal val info: ShortcutInfo)

/** An app's shortcuts (the ones its long-press menu offers in any launcher) and starting them. */
class AppShortcuts(context: Context, private val iconSizePx: Int) {

    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val densityDpi = appContext.resources.displayMetrics.densityDpi

    /**
     * Up to [MAX] enabled shortcuts of [app]'s activity: the ones declared in its manifest first,
     * then the ones it added at runtime, each in the app's own rank order. Empty when the launcher
     * isn't the default home (only it may read shortcuts) or the app's profile is locked.
     */
    suspend fun load(app: AppInfo): List<AppShortcut> = withContext(Dispatchers.Default) {
        if (!launcherApps.hasShortcutHostPermission()) return@withContext emptyList()
        val query = ShortcutQuery()
            .setPackage(app.packageName)
            .setActivity(app.info.componentName)
            .setQueryFlags(ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC)
        val found = try {
            launcherApps.getShortcuts(query, app.user).orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "Shortcuts not readable for ${app.key}", e)
            emptyList()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Shortcuts not readable for ${app.key}", e)
            emptyList()
        }
        ShortcutOrder.pick(found.filter { it.isEnabled }, ShortcutInfo::isDeclaredInManifest, ShortcutInfo::getRank, MAX)
            .map { info ->
                // Stop between icon loads once nobody is waiting for the result any more.
                ensureActive()
                val label = (info.shortLabel ?: info.longLabel)?.toString().orEmpty()
                AppShortcut(label, icon(info), info)
            }
            .filter { it.label.isNotBlank() }
    }

    /** Starts [shortcut]; says so and returns false if the system refuses (app gone, disabled, profile locked). */
    fun start(shortcut: AppShortcut): Boolean = try {
        launcherApps.startShortcut(shortcut.info, null, null)
        true
    } catch (e: ActivityNotFoundException) {
        failed(shortcut, e)
    } catch (e: SecurityException) {
        failed(shortcut, e)
    } catch (e: IllegalStateException) {
        failed(shortcut, e)
    }

    private fun icon(info: ShortcutInfo): ImageBitmap? = try {
        launcherApps.getShortcutIconDrawable(info, densityDpi)?.toBitmap(iconSizePx, iconSizePx)?.asImageBitmap()
    } catch (e: RuntimeException) {
        // A bad icon resource in the app shouldn't hide its shortcut.
        Log.w(TAG, "No icon for shortcut ${info.id}", e)
        null
    }

    private fun failed(shortcut: AppShortcut, e: Exception): Boolean {
        Log.w(TAG, "Couldn't start shortcut ${shortcut.info.id}", e)
        Toast.makeText(appContext, appContext.getString(R.string.cant_open, shortcut.label), Toast.LENGTH_SHORT).show()
        return false
    }

    private companion object {
        const val TAG = "AppShortcuts"

        /** Enough to be useful without the menu taking over the screen; Android's own limit is similar. */
        const val MAX = 4
    }
}

/** Pure ordering for shortcuts, so it can be tested without Android types. */
object ShortcutOrder {
    /** Manifest-declared first, then the rest, each by ascending rank; at most [max]. */
    fun <T> pick(items: List<T>, isManifest: (T) -> Boolean, rank: (T) -> Int, max: Int): List<T> =
        items.sortedWith(compareBy<T>({ !isManifest(it) }, rank)).take(max)
}
