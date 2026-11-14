package dev.controlcenter.launcher.apps

import android.content.pm.LauncherActivityInfo
import android.os.UserHandle

/** One launchable activity, for one user profile. */
data class AppInfo(
    /** Stable id: "<user serial>/<flattened component>". Used to persist favorites. */
    val key: String,
    val label: String,
    val info: LauncherActivityInfo,
) {
    val packageName: String get() = info.componentName.packageName
    val user: UserHandle get() = info.user
}
