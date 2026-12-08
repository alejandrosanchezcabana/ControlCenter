package dev.controlcenter.launcher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import dev.controlcenter.launcher.scenes.SceneStore
import dev.controlcenter.launcher.tags.TagStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Forgets an uninstalled app wherever it was saved (Always, scenes, tags), so installing it
 * again starts fresh. Updates aren't uninstalls and never get here.
 */
object AppRemovals {

    suspend fun forget(context: Context, packageName: String, user: UserHandle) {
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        if (serial < 0) return
        val matches = AppKeys.ofPackage(serial, packageName)
        SceneStore(context).forget(matches)
        TagStore(context).forget(matches)
    }
}

/**
 * Uninstalls in the launcher's own profile, also while the launcher isn't running.
 * PACKAGE_FULLY_REMOVED is a protected broadcast that may still reach manifest receivers.
 * Uninstalls in other profiles are handled while the launcher runs, through LauncherApps.
 */
class PackageRemovedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        val app = context.applicationContext
        // Only forget an app that really is gone.
        if (isInstalled(app, packageName)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppRemovals.forget(app, packageName, Process.myUserHandle())
            } catch (e: RuntimeException) {
                Log.w(TAG, "Couldn't forget $packageName", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun isInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val TAG = "PackageRemoved"
    }
}
