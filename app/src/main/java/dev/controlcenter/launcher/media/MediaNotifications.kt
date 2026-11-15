package dev.controlcenter.launcher.media

import android.app.Notification
import android.media.session.MediaSession
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The media sessions that currently have a media notification posted. Apps such as Spotify keep a
 * paused session alive after they're closed and their notification is gone; the system's own media
 * controls hide those, and so does the strip. Filled by the notification listener; empty otherwise.
 */
object MediaNotifications {

    private val _sessions = MutableStateFlow(emptySet<MediaSession.Token>())
    val sessions: StateFlow<Set<MediaSession.Token>> = _sessions.asStateFlow()

    internal fun update(active: Array<out StatusBarNotification>) {
        _sessions.value = active.mapNotNullTo(HashSet()) {
            it.notification.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        }
    }

    internal fun clear() {
        _sessions.value = emptySet()
    }
}
