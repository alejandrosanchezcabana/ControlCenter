package dev.controlcenter.launcher.apps

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import dev.controlcenter.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Launchable apps across all user profiles, via [LauncherApps], with live updates. */
class AppRepository(private val context: Context, val icons: IconCache) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Reloads the list. Needed when visibility changes without a package or profile event,
     * e.g. gaining or losing the HOME role changes whether Private Space is visible at all.
     */
    fun refresh() {
        refreshes.tryEmit(Unit)
    }

    /** Each app uninstalled (not updated) in any profile, while collected. */
    fun removals(): Flow<Pair<String, UserHandle>> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(packageName to user)
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) = Unit
            override fun onPackageChanged(packageName: String, user: UserHandle) = Unit
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { launcherApps.unregisterCallback(callback) }
    }

    /** Emits the sorted app list now and again whenever a package is added, removed or changed. */
    fun apps(): Flow<List<AppInfo>> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
                packageNames.forEach(::changed)
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
                packageNames.forEach(::changed)

            private fun changed(packageName: String) {
                icons.evict(packageName)
                trySend(Unit)
            }
        }
        // Profiles (work profile, private space) appearing, going away or pausing.
        val profileReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val profileActions = IntentFilter().apply {
            addAction(Intent.ACTION_PROFILE_ADDED)
            addAction(Intent.ACTION_PROFILE_REMOVED)
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        trySend(Unit)
        launch { refreshes.collect { trySend(Unit) } }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        context.registerReceiver(profileReceiver, profileActions, Context.RECEIVER_NOT_EXPORTED)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(profileReceiver)
        }
    }
        .conflate()
        .map { loadApps() }
        .flowOn(Dispatchers.IO)

    private fun loadApps(): List<AppInfo> {
        val apps = launcherApps.profiles.filterNot(::isLockedPrivateSpace).flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            launcherApps.getActivityList(null, user)
                .filter { it.componentName.packageName != context.packageName }
                .map { info ->
                    AppInfo(
                        key = AppKeys.of(serial, info.componentName),
                        label = info.label.toString(),
                        info = info,
                    )
                }
        }
        return AppIndex.sort(apps, AppInfo::label)
    }

    /** A locked Private Space must not reveal its apps (list, search or favorites). */
    private fun isLockedPrivateSpace(user: UserHandle): Boolean =
        launcherApps.getLauncherUserInfo(user)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE &&
            userManager.isQuietModeEnabled(user)

    fun launch(app: AppInfo) = guarded(app) {
        launcherApps.startMainActivity(app.info.componentName, app.user, null, null)
    }

    fun openAppInfo(app: AppInfo) = guarded(app) {
        launcherApps.startAppDetailsActivity(app.info.componentName, app.user, null, null)
    }

    fun canUninstall(app: AppInfo): Boolean =
        app.info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0

    fun uninstall(app: AppInfo) = guarded(app) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * The list can be briefly stale (app just removed, profile paused), and the system then
     * throws instead of starting the activity. A home screen must not crash on that.
     * Returns whether [start] succeeded.
     */
    private inline fun guarded(app: AppInfo, start: () -> Unit): Boolean = try {
        start()
        true
    } catch (e: ActivityNotFoundException) {
        failed(app, e)
    } catch (e: SecurityException) {
        failed(app, e)
    } catch (e: IllegalStateException) {
        failed(app, e)
    }

    private fun failed(app: AppInfo, e: Exception): Boolean {
        Log.w(TAG, "Couldn't start ${app.key}", e)
        Toast.makeText(context, context.getString(R.string.cant_open, app.label), Toast.LENGTH_SHORT).show()
        return false
    }

    private companion object {
        const val TAG = "AppRepository"
    }
}
