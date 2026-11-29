package app.olauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import androidx.appcompat.widget.AppCompatTextView
import app.olauncher.helper.isSystemAnimationsDisabled
import kotlin.math.min

/**
 * Battery percentage that, while charging, gets a thin ring around it with a bright
 * point and fading tail circling endlessly. Not charging: just the number.
 */
class ChargingRingTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    var charging: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            updateAnimation()
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val stroke = 1.4f * density
    private val bounds = RectF()
    private var angle = 0f
    private var animator: ValueAnimator? = null

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val radius = min(w, h) / 2f - stroke
        bounds.set(w / 2f - radius, h / 2f - radius, w / 2f + radius, h / 2f + radius)
        val color = currentTextColor
        // Tail fades in from transparent to the full text color at the head
        arcPaint.shader = SweepGradient(
            w / 2f, h / 2f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, color),
            floatArrayOf(0f, 0.55f, 1f)
        )
        trackPaint.color = (color and 0x00FFFFFF) or (0x26 shl 24) // ~15% white
    }

    override fun onDraw(canvas: Canvas) {
        if (charging && bounds.width() > 0) {
            canvas.drawOval(bounds, trackPaint)
            if (context.isSystemAnimationsDisabled()) {
                canvas.drawOval(bounds, arcPaint.apply { shader = null; color = currentTextColor })
            } else {
                canvas.save()
                canvas.rotate(angle, bounds.centerX(), bounds.centerY())
                // Arc ends at 360°, where the gradient is brightest
                canvas.drawArc(bounds, 0f, 359.9f, false, arcPaint)
                canvas.restore()
            }
        }
        super.onDraw(canvas)
    }

    private fun updateAnimation() {
        val run = charging && isAttachedToWindow && !context.isSystemAnimationsDisabled()
        if (run && animator == null) {
            animator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 1800
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    angle = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else if (!run) {
            animator?.cancel()
            animator = null
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimation()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }
}
