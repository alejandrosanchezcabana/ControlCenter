package dev.controlcenter.launcher.media

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import dev.controlcenter.launcher.notifications.DotsListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What's playing, for the strip under the clock. [canPrevious] and [canNext] say whether the app can skip. */
class NowPlaying(
    val title: String,
    val artist: String?,
    val playing: Boolean,
    val canPrevious: Boolean,
    val canNext: Boolean,
    internal val controller: MediaController,
)

/**
 * Follows the phone's media sessions (Spotify, YouTube Music, podcasts...) and exposes the one to
 * show. Android only lets a notification listener read other apps' sessions, so this works once
 * notification access is on (the same access as notification dots). Main-thread only: [scope] must
 * run on the main thread.
 */
class MediaWatcher(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(appContext, DotsListenerService::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private var controllers: List<MediaController> = emptyList()
    private var started = false
    private var notificationsJob: Job? = null

    /** When a paused session that doesn't say when it paused was first seen paused, and at what position. */
    private class SeenPaused(val at: Long, val position: Long?)

    private val seenPausedAt = HashMap<MediaSession.Token, SeenPaused>()
    private val recheck = Runnable { update() }

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = update()
        override fun onMetadataChanged(metadata: MediaMetadata?) = update()
        override fun onSessionDestroyed() = update()
    }

    /** Starts following sessions; does nothing visible without notification access. Call when the launcher shows. */
    fun start() {
        if (started) return
        try {
            manager.addOnActiveSessionsChangedListener(sessionsChanged, listener, handler)
            started = true
            watch(manager.getActiveSessions(listener))
            // A paused session shows or hides as its notification comes and goes.
            notificationsJob = scope.launch { MediaNotifications.sessions.collect { update() } }
        } catch (e: SecurityException) {
            // No notification access (yet): no strip.
            Log.i(TAG, "Media sessions not readable without notification access")
            stop()
        }
    }

    /** Stops following and clears the strip. Call when the launcher is hidden. */
    fun stop() {
        if (started) { val _ = runCatching { manager.removeOnActiveSessionsChangedListener(sessionsChanged) } }
        started = false
        handler.removeCallbacks(recheck)
        // seenPausedAt is kept, so a session that stays paused while the launcher is hidden doesn't
        // start its timeout again when the launcher comes back (trackPaused resets it if it played).
        // Without a known position past the start, playing in between can't be told apart: drop those.
        seenPausedAt.values.removeAll { (it.position ?: 0L) <= 0L }
        notificationsJob?.cancel()
        notificationsJob = null
        watch(emptyList())
    }

    fun playPause(now: NowPlaying) {
        val controls = now.controller.transportControls
        if (now.playing) controls.pause() else controls.play()
    }

    fun next(now: NowPlaying) = now.controller.transportControls.skipToNext()

    fun previous(now: NowPlaying) = now.controller.transportControls.skipToPrevious()

    /** Opens the playing app: its own "now playing" screen if it offers one, else its main screen. */
    fun open(now: NowPlaying) {
        val session = now.controller.sessionActivity
        if (session != null) {
            try {
                // The launcher is in front, so it may let the app start its activity from this tap.
                val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(startMode())
                session.send(appContext, 0, null, null, null, null, options.toBundle())
                return
            } catch (e: PendingIntent.CanceledException) {
                Log.w(TAG, "Session activity gone, opening the app instead", e)
            }
        }
        val launch = appContext.packageManager.getLaunchIntentForPackage(now.controller.packageName) ?: return
        try {
            appContext.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Couldn't open ${now.controller.packageName}", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open ${now.controller.packageName}", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun startMode(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }

    private fun watch(sessions: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = sessions
        sessions.forEach { it.registerCallback(callback, handler) }
        update()
    }

    private fun update() {
        handler.removeCallbacks(recheck)
        val notified = MediaNotifications.sessions.value
        val now = SystemClock.elapsedRealtime()
        if (started) trackPaused(now)
        val pausedFor = { controller: MediaController -> now - pausedSince(controller, now) }
        val picked = MediaPick.choose(
            controllers,
            state = { it.playbackState?.state },
            hasTitle = { title(it) != null },
            hasNotification = { it.sessionToken in notified },
            pausedFor = pausedFor,
        )
        // A paused track hides once it's been paused too long, with no event to say so: check again then.
        if (picked != null && picked.playbackState?.state == PlaybackState.STATE_PAUSED) {
            handler.postDelayed(recheck, MediaPick.PAUSED_TIMEOUT_MS - pausedFor(picked) + 1)
        }
        _nowPlaying.value = picked?.let { controller ->
            val actions = controller.playbackState?.actions ?: 0L
            NowPlaying(
                title = title(controller).orEmpty(),
                artist = controller.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() },
                playing = MediaPick.isPlaying(controller.playbackState?.state),
                canPrevious = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                canNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
                controller = controller,
            )
        }
    }

    /**
     * Notes when each paused session without its own pause time was first seen paused, whether or
     * not it's the one shown, and forgets sessions that are no longer paused. Only while started:
     * after [stop] the list is empty, which says nothing about the sessions.
     */
    private fun trackPaused(now: Long) {
        val paused = controllers.filter { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        seenPausedAt.keys.retainAll(paused.mapTo(HashSet()) { it.sessionToken })
        paused.filter { reportedPauseTime(it, now) == null }.forEach { controller ->
            val position = controller.playbackState?.position
            // A different position means it played (unseen, while the launcher was hidden) and paused again.
            if (seenPausedAt[controller.sessionToken]?.position != position) {
                seenPausedAt[controller.sessionToken] = SeenPaused(now, position)
            }
        }
    }

    /** When the session paused: its own last update time, else when this watcher first saw it paused. */
    private fun pausedSince(controller: MediaController, now: Long): Long =
        reportedPauseTime(controller, now)
            ?: seenPausedAt.getOrPut(controller.sessionToken) { SeenPaused(now, controller.playbackState?.position) }.at

    private fun reportedPauseTime(controller: MediaController, now: Long): Long? =
        controller.playbackState?.lastPositionUpdateTime?.takeIf { it in 1..now }

    private fun title(controller: MediaController): String? =
        controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }

    private companion object {
        const val TAG = "MediaWatcher"
    }
}

/** Which session the strip shows. Pure, so it can be tested without Android. */
object MediaPick {
    fun isPlaying(state: Int?): Boolean =
        state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

    /** How long a paused track stays. Android's own media controls wait 10 minutes. */
    const val PAUSED_TIMEOUT_MS = 2 * 60 * 1000L

    /**
     * The first playing session with a title (sessions come most important first), else the first
     * paused one that still has its media notification and was paused less than
     * [PAUSED_TIMEOUT_MS] ago ([pausedFor], in ms), so a paused track can be resumed. A paused
     * session without one, or paused for longer, belongs to an app that was likely closed (Spotify
     * keeps its session, and sometimes its notification, alive), so it doesn't show. Stopped,
     * errored or untitled sessions don't show either.
     */
    fun <T> choose(
        sessions: List<T>,
        state: (T) -> Int?,
        hasTitle: (T) -> Boolean,
        hasNotification: (T) -> Boolean,
        pausedFor: (T) -> Long,
    ): T? =
        sessions.firstOrNull { isPlaying(state(it)) && hasTitle(it) }
            ?: sessions.firstOrNull {
                state(it) == PlaybackState.STATE_PAUSED && hasTitle(it) && hasNotification(it) &&
                    pausedFor(it) < PAUSED_TIMEOUT_MS
            }
}
