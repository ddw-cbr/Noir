package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
class WidgetStackTest {

    private fun find(root: View): WidgetStackView? {
        if (root is WidgetStackView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) find(root.getChildAt(i))?.let { return it }
        return null
    }

    @Test
    fun swipeSwitchesStackPages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        prefs.noteText = "Бележка"
        prefs.widgets = listOf(HomeWidgets.stackOf(listOf(HomeWidgets.NOTE, HomeWidgets.ALARM, HomeWidgets.BATTERY)))

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(1))
        val stack = find(activity.findViewById(R.id.widgetsTop))
        assertNotNull(stack)
        stack!!
        assertEquals(3, stack.childCount)
        assertEquals(0, stack.current)

        val y = stack.height / 2f
        val w = stack.width.toFloat()
        val t = SystemClock.uptimeMillis()
        fun swipe(from: Float, to: Float, capture: String? = null) {
            stack.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, from, y, 0))
            for (i in 1..6) stack.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 16L, MotionEvent.ACTION_MOVE, from + (to - from) * i / 6f, y, 0))
            if (capture != null) {
                val root = activity.window.decorView
                val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                Canvas(b).apply { drawColor(Color.BLACK); root.draw(this) }
                val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
                File(dir, "$capture.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            stack.dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_UP, to, y, 0))
            looper.idleFor(Duration.ofMillis(500))
        }

        swipe(w * 0.9f, w * 0.35f, capture = "widget_stack_mid_swipe") // finger left: next
        assertEquals(1, stack.current)
        swipe(w * 0.9f, w * 0.2f)
        assertEquals(2, stack.current)
        swipe(w * 0.9f, w * 0.2f) // loops around
        assertEquals(0, stack.current)
        swipe(w * 0.2f, w * 0.9f) // finger right: previous
        assertEquals(2, stack.current)
        swipe(w * 0.5f, w * 0.45f) // tiny move: stays
        assertEquals(2, stack.current)

        // The page is remembered
        val again = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        looper.idleFor(Duration.ofSeconds(1))
        assertEquals(2, find(again.findViewById(R.id.widgetsTop))!!.current)
    }
}
