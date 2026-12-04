package app.olauncher.ui

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Wraps another app's widget and notices a long press on it (the widget itself only knows taps),
 * the same way home screen launchers do. After the long press the touch is taken from the widget.
 */
class LongPressFrame(context: Context, private val onLongPress: () -> Unit) : FrameLayout(context) {

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var fired = false
    private val check = Runnable {
        fired = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress()
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fired = false
                downX = event.x
                downY = event.y
                postDelayed(check, ViewConfiguration.getLongPressTimeout().toLong())
            }

            MotionEvent.ACTION_MOVE ->
                if (abs(event.x - downX) > slop || abs(event.y - downY) > slop) removeCallbacks(check)

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(check)
        }
        // Once the long press fired, the widget must not also get a click
        return fired
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(check)
            fired = false
        }
        return fired
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(check)
        super.onDetachedFromWindow()
    }
}
