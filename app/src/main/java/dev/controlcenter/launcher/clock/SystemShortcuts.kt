package dev.controlcenter.launcher.clock

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContentUris
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.util.Log
import android.widget.Toast
import dev.controlcenter.launcher.R

/** Opens the system clock and weather apps from the header. */
class SystemShortcuts(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /**
     * Opens the clock app like its icon would. Its SHOW_ALARMS screen can't be started directly:
     * some clock apps (Samsung Clock) require the SET_ALARM permission for it, also when picked from a chooser.
     * So pick the clock app ourselves: the default SHOW_ALARMS handler if one is set, else the
     * first handler with a launcher activity. The intent itself is only the last resort.
     */
    fun openClock() {
        start(R.string.clock_label) {
            val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pm = context.packageManager
            // With several handlers and no default, resolveActivity returns the system chooser ("android").
            val default = pm.resolveActivity(showAlarms, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeIf { it != "android" }
            val handlers = pm.queryIntentActivities(showAlarms, PackageManager.MATCH_DEFAULT_ONLY)
                .map { it.activityInfo.packageName }
            val app = (listOfNotNull(default) + handlers).distinct().firstNotNullOfOrNull { packageName ->
                launcherApps.getActivityList(packageName, Process.myUserHandle()).firstOrNull()
            }
            if (app != null) {
                launcherApps.startMainActivity(app.componentName, app.user, null, null)
            } else {
                context.startActivity(showAlarms)
            }
        }
    }

    /** Opens the calendar app on today (the documented calendar "time" URI), else just the app. */
    fun openCalendar() {
        start(R.string.calendar_label) {
            val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                .let { ContentUris.withAppendedId(it, System.currentTimeMillis()) }
            val view = Intent(Intent.ACTION_VIEW, today).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(view)
            } catch (e: ActivityNotFoundException) {
                val app = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(app)
            }
        }
    }

    /**
     * There's no standard "show weather" intent, so look for a phone maker's or Google's
     * weather app and fall back to a web search.
     */
    fun openWeather() {
        start(R.string.weather_label) {
            val app = WEATHER_PACKAGES.firstNotNullOfOrNull { packageName ->
                launcherApps.getActivityList(packageName, Process.myUserHandle()).firstOrNull()
            }
            if (app != null) {
                launcherApps.startMainActivity(app.componentName, app.user, null, null)
            } else {
                val search = Intent(Intent.ACTION_WEB_SEARCH)
                    .putExtra(SearchManager.QUERY, context.getString(R.string.weather_label))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(search)
            }
        }
    }

    private inline fun start(label: Int, block: () -> Unit) {
        try {
            block()
        } catch (e: ActivityNotFoundException) {
            failed(label, e)
        } catch (e: SecurityException) {
            failed(label, e)
        }
    }

    private fun failed(label: Int, e: Exception) {
        val name = context.getString(label)
        Log.w(TAG, "Couldn't open $name", e)
        Toast.makeText(context, context.getString(R.string.cant_open, name), Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val TAG = "SystemShortcuts"
        val WEATHER_PACKAGES = listOf(
            "com.sec.android.daemonapp", // Samsung
            "com.miui.weather2", // Xiaomi
            "net.oneplus.weather", // OnePlus
            "com.coloros.weather2", // Oppo / Realme
            "com.huawei.android.totemweather", // Huawei / Honor
            "com.google.android.apps.weather", // Google
        )
    }
}
