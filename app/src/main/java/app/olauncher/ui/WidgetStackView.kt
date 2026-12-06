package app.olauncher.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Several widgets in one spot. Swipe left or right to slide to the next one; the stack loops around.
 * All pages are measured, so the stack keeps the height of its tallest widget.
 */
class WidgetStackView(context: Context) : FrameLayout(context) {

    var onPageChanged: ((Int) -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val minFlingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity * 4
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var velocity: VelocityTracker? = null
    private var animator: ValueAnimator? = null

    var current = 0
        private set

    private val pages get() = (0 until childCount).map { getChildAt(it) }

    fun setPage(index: Int) {
        if (childCount == 0) return
        current = Math.floorMod(index, childCount)
        pages.forEachIndexed { i, page ->
            page.translationX = 0f
            page.visibility = if (i == current) View.VISIBLE else View.INVISIBLE
        }
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        setPage(current)
    }

    private fun neighbour(direction: Int) = getChildAt(Math.floorMod(current + direction, childCount))

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (childCount < 2) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                downX = event.x
                downY = event.y
                dragging = false
                velocity?.recycle()
                velocity = VelocityTracker.obtain().apply { addMovement(event) }
            }

            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                val dx = event.x - downX
                val dy = event.y - downY
                // A sideways drag belongs to the stack; taps and vertical moves stay with the widget
                if (abs(dx) > slop && abs(dx) > abs(dy)) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (childCount < 2) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            velocity?.recycle()
            velocity = VelocityTracker.obtain()
        }
        velocity?.addMovement(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Reached when no widget under the finger took the touch (e.g. below a shorter page)
                animator?.cancel()
                downX = event.x
                downY = event.y
                dragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                if (!dragging && abs(dx) > slop && abs(dx) > abs(event.y - downY)) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) layoutDrag(dx)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return true
                dragging = false
                val dx = event.x - downX
                velocity?.computeCurrentVelocity(1000)
                val vx = velocity?.xVelocity ?: 0f
                val turn = event.actionMasked == MotionEvent.ACTION_UP &&
                        (abs(dx) > width * 0.3f || (abs(vx) > minFlingVelocity && vx * dx > 0))
                settle(dx, if (turn) (if (dx < 0) 1 else -1) else 0)
                return true
            }
        }
        return false
    }

    /** Current page follows the finger; the page it's moving towards slides in beside it */
    private fun layoutDrag(dx: Float) {
        val currentPage = getChildAt(current)
        currentPage.translationX = dx
        val next = neighbour(1)
        val previous = neighbour(-1)
        pages.forEach { if (it !== currentPage) it.visibility = View.INVISIBLE }
        if (dx < 0) {
            next.visibility = View.VISIBLE
            next.translationX = width + dx
        } else if (dx > 0) {
            previous.visibility = View.VISIBLE
            previous.translationX = -width + dx
        }
    }

    /** Animates to the next page ([direction] 1 or -1) or back to the current one (0) */
    private fun settle(fromDx: Float, direction: Int) {
        val target = when (direction) {
            1 -> -width.toFloat()
            -1 -> width.toFloat()
            else -> 0f
        }
        animator?.cancel()
        animator = ValueAnimator.ofFloat(fromDx, target).apply {
            duration = 260
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { layoutDrag(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (direction != 0) {
                        setPage(current + direction)
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onPageChanged?.invoke(current)
                    } else setPage(current)
                }
            })
            start()
        }
    }

    /**
     * Widgets with lists ask their parents not to steal the touch once they scroll. The stack still
     * needs to see sideways swipes, so it passes the request on to its own parents but keeps watching.
     */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (childCount < 2) super.requestDisallowInterceptTouchEvent(disallowIntercept)
        else parent?.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        velocity?.recycle()
        velocity = null
        super.onDetachedFromWindow()
    }
}
