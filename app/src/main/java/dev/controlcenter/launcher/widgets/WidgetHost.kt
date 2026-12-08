package dev.controlcenter.launcher.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.hypot

/** AppWidgetHost whose views report long-presses, so the launcher can show its widget menu. */
class LauncherWidgetHost(context: Context) : AppWidgetHost(context.applicationContext, HOST_ID) {

    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        LongPressWidgetHostView(context)

    /**
     * Bumped when widget apps may have come or gone, so hosted widgets look up their provider
     * again: an app uninstalled while the launcher is open or in the background shows as
     * unavailable (with its menu) instead of a stale view.
     */
    var providersVersion by mutableIntStateOf(0)
        private set

    override fun onProvidersChanged() {
        providersVersion++
    }

    override fun startListening() {
        super.startListening()
        providersVersion++
    }

    companion object {
        const val HOST_ID = 0x4c43 // "LC"
    }
}

/**
 * Widget view that detects a long-press anywhere on it (widgets rarely handle one themselves).
 * Once it fires, the widget's own touch handling is cancelled so it doesn't also get a tap.
 */
class LongPressWidgetHostView(context: Context) : AppWidgetHostView(context) {

    var onLongPress: (() -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val timeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var longPressed = false
    private var verticalLocked = false
    private var multiTouch = false

    private val trigger = Runnable {
        longPressed = true
        val now = android.os.SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, downX, downY, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress?.invoke()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressed = false
                verticalLocked = false
                multiTouch = false
                downX = event.x
                downY = event.y
                postDelayed(trigger, timeout)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                if (hypot(dx, dy) > slop) removeCallbacks(trigger)
                // A gesture that starts vertical stays the widget's, so a slightly diagonal
                // scroll through a list can't flip a pager halfway. Super skips the no-op below.
                // Single finger only: after a second finger, index 0 may not be the finger at down.
                if (!verticalLocked && !multiTouch && dy > slop && dy > dx) {
                    verticalLocked = true
                    super.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                removeCallbacks(trigger)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(trigger)
        }
        if (longPressed) return true
        super.dispatchTouchEvent(event)
        // Keep the gesture even over non-clickable parts, so the long-press timer sees UP/CANCEL.
        return true
    }

    /**
     * Stops here instead of reaching Compose. A scrolling widget (a list, a calendar) asks its
     * parents not to intercept once it starts to scroll. If that reached Compose's AndroidView
     * holder, the widget would take every event first and the pagers above it (the stack's and
     * the launcher's pages) would never see a horizontal swipe that starts on the widget.
     * Vertical scrolling keeps working: [dispatchTouchEvent] makes that request itself, but only
     * for a gesture that starts vertical.
     */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit

    override fun onDetachedFromWindow() {
        removeCallbacks(trigger)
        super.onDetachedFromWindow()
    }
}
