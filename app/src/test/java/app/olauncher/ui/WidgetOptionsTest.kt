package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class WidgetOptionsTest {

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun longPressOnAnotherAppsWidgetOpensOptionsWithoutClicking() {
        var longPressed = 0
        var clicked = 0
        val frame = LongPressFrame(context) { longPressed++ }
        val widget = View(context).apply { setOnClickListener { clicked++ } }
        frame.addView(widget, FrameLayout.LayoutParams(300, 200))
        // On a real screen, like on the phone
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        activity.setContentView(frame, ViewGroup.LayoutParams(300, 200))
        shadowOf(Looper.getMainLooper()).idle()
        val t = SystemClock.uptimeMillis()

        // Tap: the widget gets it
        frame.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 50f, 50f, 0))
        frame.dispatchTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, 50f, 50f, 0))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, clicked)
        assertEquals(0, longPressed)

        // Hold: the menu opens and the widget gets no click
        frame.dispatchTouchEvent(MotionEvent.obtain(t, t + 100, MotionEvent.ACTION_DOWN, 50f, 50f, 0))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
        frame.dispatchTouchEvent(MotionEvent.obtain(t, t + 900, MotionEvent.ACTION_UP, 50f, 50f, 0))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, longPressed)
        assertEquals(1, clicked)
    }

    /** "Transparent background": only the background goes, text, icon and button keep their colours */
    @Test
    fun transparentBackgroundKeepsContent() {
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        fun widget(percent: Int): NoirWidgetHostView {
            val host = NoirWidgetHostView(activity)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(40, 30, 40, 30)
                background = GradientDrawable().apply { cornerRadius = 40f; setColor(Color.rgb(45, 45, 52)) }
                addView(TextView(activity).apply {
                    text = "Задачи"; setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f); setTextColor(Color.rgb(138, 180, 248))
                })
                listOf("○  Купи хляб", "○  Обади се в банката").forEach {
                    addView(TextView(activity).apply { text = it; setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f); setTextColor(Color.WHITE) })
                }
                addView(TextView(activity).apply {
                    text = "  + Нова  "; setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); setTextColor(Color.BLACK)
                    background = GradientDrawable().apply { cornerRadius = 30f; setColor(Color.rgb(138, 180, 248)) }
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            host.addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            host.measure(View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, 700, 360)
            host.backgroundPercent = percent
            host.clearBackground()
            return host
        }
        val full = widget(100)
        val half = widget(50)
        val clear = widget(0)
        val card = clear.getChildAt(0) as LinearLayout
        assertEquals("card background fully clear", 0, card.background.alpha)
        assertEquals(127, (half.getChildAt(0) as LinearLayout).background.alpha)
        assertEquals("button keeps its own background", 255, card.getChildAt(3).background.alpha)
        assertEquals(Color.rgb(138, 180, 248), (card.getChildAt(0) as TextView).currentTextColor)

        val out = Bitmap.createBitmap(2180, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { drawColor(Color.BLACK) }
        listOf(full, half, clear).forEachIndexed { i, v ->
            canvas.save(); canvas.translate(20f + i * 720f, 20f); v.draw(canvas); canvas.restore()
        }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "widget_transparent_styles.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertFalse(out.isRecycled)
    }
}
