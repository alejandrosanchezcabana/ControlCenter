package dev.controlcenter.launcher.ui

import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInput
import org.junit.Test

/**
 * Regression test for #147. The system's predictive-back animation can deliver a frame after a
 * dialog or sheet has closed and its input has left the dispatcher. navigationevent 1.1.x threw
 * IllegalStateException there, which crashed the launcher; 1.2.0 ignores the event.
 *
 * Each test sends one event to a fresh input, so a failure points at the event that threw.
 */
class BackGestureTest {
    /** An input with no dispatcher, like a closed dialog's. */
    private class DetachedInput : NavigationEventInput() {
        fun started() = dispatchOnBackStarted(NavigationEvent())
        fun progressed() = dispatchOnBackProgressed(NavigationEvent())
        fun cancelled() = dispatchOnBackCancelled()
        fun completed() = dispatchOnBackCompleted()
    }

    /** The crash in #147: a progress frame from the back animation after the input was removed. */
    @Test
    fun progressAfterTheInputIsRemovedIsIgnored() {
        DetachedInput().progressed()
    }

    @Test
    fun startAfterTheInputIsRemovedIsIgnored() {
        DetachedInput().started()
    }

    @Test
    fun cancelAfterTheInputIsRemovedIsIgnored() {
        DetachedInput().cancelled()
    }

    @Test
    fun completionAfterTheInputIsRemovedIsIgnored() {
        DetachedInput().completed()
    }
}
