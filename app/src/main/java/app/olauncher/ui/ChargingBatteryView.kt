package app.olauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import app.olauncher.helper.isSystemAnimationsDisabled

/**
 * Thin battery outline that keeps filling up while the phone charges: the fill grows from empty
 * to the current level, rests a moment and starts again. Line style matches Noir's icons.
 */
class ChargingBatteryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    /** Battery level 0..100: how far each fill goes */
    var level: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var color: Int = 0xFFFFFFFF.toInt()
        set(value) {
            field = value
            outline.color = value
            fill.color = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val stroke = 1.4f * density
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = this@ChargingBatteryView.color
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = this@ChargingBatteryView.color
    }
    private val body = RectF()
    private val nub = RectF()
    private val inner = RectF()

    /** 0..1 of the way to [level] */
    private var progress = 1f
    private var animator: ValueAnimator? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val nubWidth = 2.5f * density
        val half = stroke / 2f
        body.set(half, half, w - nubWidth - half, h - half)
        nub.set(w - nubWidth, h * 0.32f, w.toFloat(), h * 0.68f)
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 3f * density
        canvas.drawRoundRect(body, radius, radius, outline)
        canvas.drawRoundRect(nub, density, density, fill)
        val gap = stroke + 1.2f * density
        val fraction = (level / 100f) * progress
        if (fraction > 0f) {
            inner.set(body.left + gap, body.top + gap, body.left + gap + (body.width() - 2 * gap) * fraction, body.bottom - gap)
            canvas.drawRoundRect(inner, radius / 2, radius / 2, fill)
        }
    }

    private fun start() {
        if (animator != null) return
        if (context.isSystemAnimationsDisabled()) {
            progress = 1f
            invalidate()
            return
        }
        // 0 -> full in 1.4 s, then hold until the 2.2 s cycle ends
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2200
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val t = (it.animatedValue as Float) / (1400f / 2200f)
                progress = DecelerateInterpolator(1.5f).getInterpolation(t.coerceAtMost(1f))
                invalidate()
            }
            start()
        }
    }

    private fun stop() {
        animator?.cancel()
        animator = null
        progress = 1f
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (isShown && isAttachedToWindow) start() else stop()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isShown) start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
