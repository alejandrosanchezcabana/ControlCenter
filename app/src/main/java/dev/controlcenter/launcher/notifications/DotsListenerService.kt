package dev.controlcenter.launcher.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Watches notifications so apps can show a dot. It only reads which app posted what kind of
 * notification, never its content. Runs only while the user has granted notification access.
 */
class DotsListenerService : NotificationListenerService() {

    override fun onListenerConnected() = rebuild()

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) = rebuild()

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) = rebuild()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = rebuild()

    override fun onListenerDisconnected() = NotificationDots.update(emptySet())

    /** Recomputed from scratch each time: there are few notifications, and it can't drift. */
    private fun rebuild() {
        val active = try {
            activeNotifications.orEmpty()
        } catch (e: SecurityException) {
            // Access was revoked between the callback and this call.
            Log.w(TAG, "Notifications not readable", e)
            NotificationDots.update(emptySet())
            return
        }
        val ranking = Ranking()
        NotificationDots.update(
            active.filter { sbn ->
                val canShowBadge = currentRanking?.getRanking(sbn.key, ranking) != true || ranking.canShowBadge()
                DotRule.counts(ongoing = sbn.isOngoing, canShowBadge = canShowBadge)
            }.mapTo(HashSet()) { NotifiedApp(it.packageName, it.user) },
        )
    }

    private companion object {
        const val TAG = "DotsListenerService"
    }
}
