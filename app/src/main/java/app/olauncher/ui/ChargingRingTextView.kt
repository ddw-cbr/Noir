package app.olauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.appcompat.widget.AppCompatTextView
import app.olauncher.helper.isSystemAnimationsDisabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Battery percentage inside a ring.
 * - Not charging: a plain circle whose line gets thinner as the battery drains.
 * - Charging: the circle turns wavy and the waves keep flowing around it.
 */
class ChargingRingTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    /** Battery level 0..100, sets the ring thickness */
    var level: Int = 100
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var charging: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            animateAmplitude()
            updateWaveAnimation()
        }

    // Line thickness and wave height follow the ring's size
    private var minStroke = 0f
    private var maxStroke = 0f
    private var maxAmplitude = 0f
    private val waves = 12

    /** 0 = smooth circle, 1 = full waves */
    private var amplitude = 0f
    private var phase = 0f
    private var waveAnimator: ValueAnimator? = null
    private var amplitudeAnimator: ValueAnimator? = null
    private val path = Path()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    private val animationsOff get() = context.isSystemAnimationsDisabled()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h).toFloat()
        minStroke = (size * 0.014f).coerceAtLeast(1f)
        maxStroke = size * 0.05f
        maxAmplitude = size * 0.03f
    }

    override fun onDraw(canvas: Canvas) {
        val stroke = minStroke + (maxStroke - minStroke) * level / 100f
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - maxStroke / 2f - maxAmplitude - 1f
        if (radius > 0) {
            paint.strokeWidth = stroke
            paint.color = currentTextColor
            val wave = maxAmplitude * amplitude
            if (wave < 0.05f) {
                canvas.drawCircle(cx, cy, radius, paint)
            } else {
                path.reset()
                val steps = 180
                for (i in 0..steps) {
                    val t = (2 * PI * i / steps).toFloat()
                    val r = radius + wave * sin(waves * t + phase)
                    val x = cx + r * cos(t)
                    val y = cy + r * sin(t)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
        }
        super.onDraw(canvas)
    }

    /** Waves grow in when charging starts and settle back into a circle when it stops */
    private fun animateAmplitude() {
        val target = if (charging) 1f else 0f
        amplitudeAnimator?.cancel()
        if (animationsOff || !isAttachedToWindow) {
            amplitude = target
            invalidate()
            return
        }
        amplitudeAnimator = ValueAnimator.ofFloat(amplitude, target).apply {
            duration = 450
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                amplitude = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun updateWaveAnimation() {
        val run = charging && isAttachedToWindow && !animationsOff
        if (run && waveAnimator == null) {
            waveAnimator = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
                duration = 1400
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    phase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else if (!run) {
            waveAnimator?.cancel()
            waveAnimator = null
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        amplitude = if (charging) 1f else 0f
        updateWaveAnimation()
    }

    override fun onDetachedFromWindow() {
        waveAnimator?.cancel()
        waveAnimator = null
        amplitudeAnimator?.cancel()
        super.onDetachedFromWindow()
    }
}
