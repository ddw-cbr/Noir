package app.olauncher.ui

import android.animation.ValueAnimator
import android.appwidget.AppWidgetHostView
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.TextView
import app.olauncher.data.Prefs
import app.olauncher.helper.FontManager
import app.olauncher.helper.isSystemAnimationsDisabled
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * While the phone charges, everything on the home screen "breathes": text slowly gets bolder and
 * lighter again, and the whole screen grows by about one percent. Subtle on purpose.
 * Widgets from other apps only follow the gentle scale, their contents are left alone.
 */
class BreathingEffect(private val root: ViewGroup, private val scaled: View, private val prefs: Prefs) {

    private companion object {
        const val CYCLE_MS = 3600L
        const val EXTRA_WEIGHT = 150   // how much bolder text gets at the peak (light -> regular)
        const val WEIGHT_STEP = 25     // weights are cached in steps, so the font isn't rebuilt every frame
        const val MAX_SCALE = 0.012f   // +1.2% at the peak
    }

    private var animator: ValueAnimator? = null
    private val originals = WeakHashMap<TextView, Pair<Typeface?, Int>>()
    private var lastStep = -1

    val isRunning get() = animator != null

    fun setCharging(charging: Boolean) {
        if (charging && prefs.breatheWhenCharging && !root.context.isSystemAnimationsDisabled()) start() else stop()
    }

    private fun start() {
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = CYCLE_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { apply(it.animatedValue as Float) }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
        lastStep = -1
        // Back to normal
        scaled.scaleX = 1f
        scaled.scaleY = 1f
        originals.forEach { (view, original) -> view.typeface = original.first }
        originals.clear()
    }

    /** [phase] 0..1 over one breath; intensity eases in and out like breathing */
    private fun apply(phase: Float) {
        val intensity = ((1 - cos(2 * PI * phase)) / 2).toFloat()
        val scale = 1f + MAX_SCALE * intensity
        scaled.pivotX = scaled.width / 2f
        scaled.pivotY = scaled.height / 2f
        scaled.scaleX = scale
        scaled.scaleY = scale

        val step = (intensity * EXTRA_WEIGHT / WEIGHT_STEP).roundToInt()
        if (step == lastStep) return
        lastStep = step
        textViews(root).forEach { view ->
            val (_, base) = originals.getOrPut(view) { view.typeface to baseWeight(view.typeface) }
            val weight = (base + step * WEIGHT_STEP).coerceIn(100, 900)
            view.typeface = if (step == 0) originals[view]?.first
            else FontManager.typefaceAtWeight(view.context, prefs, weight)
        }
    }

    private fun baseWeight(typeface: Typeface?): Int = when {
        typeface == null -> 400
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> typeface.weight
        typeface.isBold -> 700
        else -> if (prefs.boldFont) 400 else 300
    }

    /** All visible text on the home screen, but never inside other apps' widgets */
    private fun textViews(group: ViewGroup): List<TextView> {
        val found = mutableListOf<TextView>()
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE || v is AppWidgetHostView || v is ImageView) return
            if (v is TextView) found += v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(group)
        return found
    }
}
