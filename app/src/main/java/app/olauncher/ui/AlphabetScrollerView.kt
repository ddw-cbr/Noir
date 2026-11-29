package app.olauncher.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min

/**
 * Letter index on the side of the app list. While a finger slides over it, the letters near
 * the finger swell and bend away from the edge in a wave, and the current letter appears large
 * next to the finger.
 */
class AlphabetScrollerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onLetterSelected: ((String) -> Unit)? = null
    var onTouchStarted: (() -> Unit)? = null

    private var letters: List<String> = emptyList()
    private var selected = -1

    /** 0 = at rest, 1 = finger down. Animated, drives the whole effect. */
    private var progress = 0f
    private var progressAnimator: ValueAnimator? = null

    /** Smoothed finger position; the wave follows it with a little lag */
    private var touchY = 0f
    private var waveY = 0f
    private var followAnimator: ValueAnimator? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val touchWidth = dp(40f)          // grab area on the edge
    private val edgePadding = dp(14f)         // letters' distance from the edge
    private val maxShift = dp(64f)            // how far the closest letter moves away from the edge
    private val waveRadius = 4.5f             // letters affected on each side of the finger
    private val letterSize = sp(11f)
    private val bubbleSize = sp(56f)

    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = letterSize
    }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = bubbleSize
    }

    var textColor: Int = 0xFFFFFFFF.toInt()
        set(value) {
            field = value
            invalidate()
        }

    fun setTypeface(typeface: Typeface?) {
        letterPaint.typeface = typeface
        bubblePaint.typeface = typeface
        invalidate()
    }

    fun setLetters(newLetters: List<String>) {
        if (newLetters == letters) return
        letters = newLetters
        selected = -1
        visibility = if (letters.size >= 2) VISIBLE else GONE
        invalidate()
    }

    // ---------- Layout of the letters ----------

    private val step: Float
        get() {
            val usable = height - paddingTop - paddingBottom - dp(16f)
            return if (letters.isEmpty()) 0f else min(dp(22f), usable / letters.size.toFloat())
        }

    private val top: Float
        get() = paddingTop + (height - paddingTop - paddingBottom - step * letters.size) / 2f

    private fun letterCenterY(index: Int) = top + step * (index + 0.5f)

    private fun indexAt(y: Float): Int =
        if (letters.isEmpty()) -1 else ((y - top) / step).toInt().coerceIn(0, letters.size - 1)

    /** 1 at the finger, easing to 0 [waveRadius] letters away */
    private fun influence(index: Int): Float {
        if (step == 0f) return 0f
        val distance = abs(letterCenterY(index) - waveY) / step
        if (distance >= waveRadius) return 0f
        return ((cos(distance / waveRadius * Math.PI) + 1) / 2).toFloat()
    }

    // ---------- Drawing ----------

    override fun onDraw(canvas: Canvas) {
        if (letters.isEmpty()) return
        val baseX = width - edgePadding
        letters.forEachIndexed { index, letter ->
            val wave = influence(index) * progress
            val isSelected = index == selected && progress > 0f
            letterPaint.textSize = letterSize * (1f + 0.9f * wave)
            letterPaint.isFakeBoldText = isSelected
            val restAlpha = if (progress > 0f) 0.45f else 0.6f
            val alpha = if (isSelected) 1f else restAlpha + (1f - restAlpha) * wave
            letterPaint.color = withAlpha(textColor, alpha)
            val x = baseX - maxShift * wave
            val y = letterCenterY(index) - (letterPaint.descent() + letterPaint.ascent()) / 2f
            canvas.drawText(letter, x, y, letterPaint)
        }

        // Big letter beside the wave
        if (selected in letters.indices && progress > 0.01f) {
            bubblePaint.color = withAlpha(textColor, progress)
            bubblePaint.textSize = bubbleSize * (0.7f + 0.3f * progress)
            val x = baseX - maxShift - dp(56f)
            val y = waveY.coerceIn(bubbleSize, height - bubbleSize / 2f) -
                    (bubblePaint.descent() + bubblePaint.ascent()) / 2f
            canvas.drawText(letters[selected], x, y, bubblePaint)
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (((color ushr 24) and 0xFF) * alpha.coerceIn(0f, 1f)).toInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    // ---------- Touch ----------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (letters.size < 2) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Only the strip along the edge belongs to the index; the rest goes to the list below
                if (event.x < width - touchWidth) return false
                parent?.requestDisallowInterceptTouchEvent(true)
                onTouchStarted?.invoke()
                touchY = event.y
                waveY = event.y
                animateProgress(1f)
                select(indexAt(event.y))
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                touchY = event.y
                follow()
                select(indexAt(event.y))
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                animateProgress(0f)
                return true
            }
        }
        return false
    }

    private fun select(index: Int) {
        if (index == selected || index !in letters.indices) return
        selected = index
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onLetterSelected?.invoke(letters[index])
        invalidate()
    }

    private fun animateProgress(target: Float) {
        progressAnimator?.cancel()
        progressAnimator = ValueAnimator.ofFloat(progress, target).apply {
            duration = if (target > progress) 160 else 260
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** Eases the wave toward the finger so it glides instead of jumping */
    private fun follow() {
        if (followAnimator?.isRunning == true) return
        followAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000
            addUpdateListener {
                val delta = touchY - waveY
                waveY += delta * 0.35f
                if (abs(delta) < 0.5f) {
                    waveY = touchY
                    cancel()
                }
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        progressAnimator?.cancel()
        followAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    companion object {
        /** Index letter for an app label: its first letter (Latin, Cyrillic, …) or # */
        fun sectionOf(label: String): String {
            val first = label.trimStart().firstOrNull() ?: return "#"
            return if (first.isLetter()) first.uppercaseChar().toString() else "#"
        }
    }
}
