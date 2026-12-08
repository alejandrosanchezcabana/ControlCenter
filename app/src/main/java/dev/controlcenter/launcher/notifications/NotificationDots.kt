package dev.controlcenter.launcher.notifications

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An app in one profile: work and personal copies of an app have separate dots. */
data class NotifiedApp(val packageName: String, val user: UserHandle)

/**
 * Which apps have notifications worth a dot. Filled by [DotsListenerService] while the user has
 * given the launcher notification access; empty otherwise.
 */
object NotificationDots {

    private val _apps = MutableStateFlow(emptySet<NotifiedApp>())
    val apps: StateFlow<Set<NotifiedApp>> = _apps.asStateFlow()

    internal fun update(apps: Set<NotifiedApp>) {
        _apps.value = apps
    }

    fun isAllowed(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(component(context))

    /** The system screen where the user turns the launcher's notification access on or off. */
    fun openAccessSettings(context: Context) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(detail)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No per-app notification access screen, opening the list", e)
            openList(context)
        } catch (e: SecurityException) {
            Log.w(TAG, "Per-app notification access screen not allowed, opening the list", e)
            openList(context)
        }
    }

    private fun openList(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No notification access settings", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification access settings not allowed", e)
        }
    }

    private fun component(context: Context) = ComponentName(context, DotsListenerService::class.java)

    private const val TAG = "NotificationDots"
}

/** Pure rule for which notifications earn a dot, so it can be tested without Android. */
object DotRule {
    /**
     * Ongoing ones (music, navigation, a running service) are status, not something unread;
     * and apps can turn badges off per channel.
     */
    fun counts(ongoing: Boolean, canShowBadge: Boolean): Boolean = !ongoing && canShowBadge
}
