package dev.controlcenter.launcher.apps

import android.content.ComponentName

/** App keys ([AppInfo.key]): "<user serial>/<flattened component>". */
object AppKeys {

    fun of(serial: Long, component: ComponentName): String = "$serial/${component.flattenToString()}"

    /** Matches the keys of every activity of [packageName] in the profile with user [serial]. */
    fun ofPackage(serial: Long, packageName: String): (String) -> Boolean {
        val prefix = "$serial/$packageName/"
        return { it.startsWith(prefix) }
    }
}
