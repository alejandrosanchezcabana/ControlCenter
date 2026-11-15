package dev.controlcenter.launcher.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaPickTest {

    private data class S(val name: String, val state: Int?, val titled: Boolean = true, val notified: Boolean = true, val pausedFor: Long = 0)

    private fun pick(vararg sessions: S) = MediaPick.choose(sessions.toList(), S::state, S::titled, S::notified, S::pausedFor)?.name

    @Test
    fun `playing wins over an earlier paused session`() {
        assertEquals("music", pick(S("podcast", PlaybackState.STATE_PAUSED), S("music", PlaybackState.STATE_PLAYING)))
    }

    @Test
    fun `buffering counts as playing`() {
        assertEquals("radio", pick(S("radio", PlaybackState.STATE_BUFFERING)))
    }

    @Test
    fun `a paused session shows when nothing plays`() {
        assertEquals("music", pick(S("music", PlaybackState.STATE_PAUSED)))
    }

    @Test
    fun `stopped, errored, stateless or untitled sessions don't show`() {
        assertNull(
            pick(
                S("a", PlaybackState.STATE_STOPPED),
                S("b", PlaybackState.STATE_ERROR),
                S("c", null),
                S("d", PlaybackState.STATE_PLAYING, titled = false),
            ),
        )
    }

    @Test
    fun `a paused session without its notification doesn't show`() {
        assertNull(pick(S("spotify", PlaybackState.STATE_PAUSED, notified = false)))
    }

    @Test
    fun `a paused session with its notification wins over an earlier closed one`() {
        assertEquals(
            "podcast",
            pick(S("spotify", PlaybackState.STATE_PAUSED, notified = false), S("podcast", PlaybackState.STATE_PAUSED)),
        )
    }

    @Test
    fun `a playing session shows without a notification`() {
        assertEquals("music", pick(S("music", PlaybackState.STATE_PLAYING, notified = false)))
    }

    @Test
    fun `a paused session hides once it has been paused too long`() {
        assertNull(pick(S("spotify", PlaybackState.STATE_PAUSED, pausedFor = MediaPick.PAUSED_TIMEOUT_MS)))
        assertEquals("spotify", pick(S("spotify", PlaybackState.STATE_PAUSED, pausedFor = MediaPick.PAUSED_TIMEOUT_MS - 1)))
    }

    @Test
    fun `a recently paused session wins over a long-paused earlier one`() {
        assertEquals(
            "podcast",
            pick(
                S("spotify", PlaybackState.STATE_PAUSED, pausedFor = MediaPick.PAUSED_TIMEOUT_MS * 2),
                S("podcast", PlaybackState.STATE_PAUSED, pausedFor = 1_000),
            ),
        )
    }
}
