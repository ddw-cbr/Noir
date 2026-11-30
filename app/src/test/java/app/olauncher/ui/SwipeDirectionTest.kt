package app.olauncher.ui

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.provider.CallLog
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Finger moving left opens recent calls, finger moving right opens the video camera. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xxhdpi")
class SwipeDirectionTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.setHomeApp(1, "Viber", FolderStore(context).create("Viber").packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        prefs.homeAppsNum = 1
    }

    private fun fling(view: View, fromX: Float, toX: Float) {
        val y = view.height / 2f
        val t = SystemClock.uptimeMillis()
        view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, y, 0))
        for (i in 1..4) {
            val x = fromX + (toX - fromX) * i / 5f
            view.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 10L, MotionEvent.ACTION_MOVE, x, y, 0))
        }
        view.dispatchTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, toX, y, 0))
    }

    private fun check(target: (MainActivity) -> View) {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(1))
        val app = shadowOf(activity.application)
        app.clearNextStartedActivities()
        val view = target(activity)
        val w = view.width.toFloat()

        fling(view, w * 0.8f, w * 0.1f) // finger moves left
        looper.idle()
        val left = app.nextStartedActivity
        assertEquals(CallLog.Calls.CONTENT_TYPE, left?.type)

        fling(view, w * 0.1f, w * 0.8f) // finger moves right
        looper.idle()
        val right = app.nextStartedActivity
        assertEquals(MediaStore.INTENT_ACTION_VIDEO_CAMERA, right?.action)
    }

    @Test
    fun emptyArea() = check { it.findViewById(R.id.mainLayout) }

    @Test
    fun onAppName() = check { it.findViewById<LinearLayout>(R.id.homeAppsLayout).getChildAt(0) }
}
