package dev.controlcenter.launcher.clock

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContentUris
import android.content.Intent
import android.content.pm.LauncherApps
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
     * Samsung Clock requires the SET_ALARM permission for it. That intent stays as the fallback,
     * for when no single app handles it or the handler has no launcher activity.
     */
    fun openClock() {
        start(R.string.clock_label) {
            val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val handler = context.packageManager.resolveActivity(showAlarms, 0)?.activityInfo?.packageName
            val app = handler?.let { launcherApps.getActivityList(it, Process.myUserHandle()).firstOrNull() }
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
     * There's no standard "show weather" intent, so look for a known weather app
     * (Samsung Weather first) and fall back to a web search.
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
            "com.sec.android.daemonapp", // Samsung Weather
            "com.google.android.apps.weather",
        )
    }
}
