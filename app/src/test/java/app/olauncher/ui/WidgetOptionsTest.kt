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
import app.olauncher.data.Constants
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

    /** What the transparent styles do to a light and a dark widget, drawn on black */
    @Test
    fun transparentStylesPicture() {
        fun card(light: Boolean): View = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 30, 40, 30)
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(if (light) Color.WHITE else Color.rgb(40, 40, 40))
            }
            listOf("Задачи", "○  Купи хляб", "○  Обади се в банката").forEach {
                addView(TextView(context).apply {
                    text = it
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setTextColor(if (light) Color.rgb(30, 30, 30) else Color.WHITE)
                })
            }
        }
        val cases = listOf(
            true to Constants.SystemWidgetStyle.ORIGINAL, true to Constants.SystemWidgetStyle.TRANSPARENT_INVERTED,
            false to Constants.SystemWidgetStyle.ORIGINAL, false to Constants.SystemWidgetStyle.TRANSPARENT,
        )
        val w = 700; val h = 330
        val out = Bitmap.createBitmap(w * 2 + 60, h * 2 + 60, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { drawColor(Color.BLACK) }
        cases.forEachIndexed { i, (light, style) ->
            val v = card(light)
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, w, h)
            val layer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(layer))
            canvas.drawBitmap(layer, (20 + (i % 2) * (w + 20)).toFloat(), (20 + (i / 2) * (h + 20)).toFloat(), HomeWidgets.colorFilterPaint(style))
        }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "widget_transparent_styles.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertFalse(out.isRecycled)
    }
}
