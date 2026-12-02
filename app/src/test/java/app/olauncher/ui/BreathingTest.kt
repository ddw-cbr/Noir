package app.olauncher.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.BatteryManager
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
@Config(sdk = [34], qualifiers = "en-w392dp-h850dp-xxhdpi")
class BreathingTest {

    private fun battery(context: Context, charging: Boolean) {
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, 64)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(
                    BatteryManager.EXTRA_STATUS,
                    if (charging) BatteryManager.BATTERY_STATUS_CHARGING else BatteryManager.BATTERY_STATUS_DISCHARGING
                )
        )
    }

    @Test
    fun textBreathesWhileCharging() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        prefs.fontId = "inter"
        val store = FolderStore(context)
        val user = android.os.Process.myUserHandle().toString()
        listOf("Chrome", "YT Music", "Messenger", "Viber").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.homeAppsNum = 4
        battery(context, charging = true)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofMillis(50))
        val name = activity.findViewById<LinearLayout>(R.id.homeAppsLayout).getChildAt(0) as TextView
        val column = activity.findViewById<View>(R.id.homeColumn)

        // Robolectric runs "infinite" animations only once, so step through one breath by hand
        val frag = activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment)!!.childFragmentManager.fragments.first()
        val breathing = frag.javaClass.getDeclaredField("breathing").apply { isAccessible = true }.get(frag) as BreathingEffect
        assertTrue("breathing should run while charging", breathing.isRunning)
        val step = BreathingEffect::class.java.getDeclaredMethod("apply", Float::class.javaPrimitiveType).apply { isAccessible = true }

        val dir = File(System.getProperty("screenshotDir") ?: "screenshots", "breathing_frames").apply { mkdirs() }
        val root = activity.window.decorView
        var peakTypeface: android.graphics.Typeface? = null
        var peakScale = 1f
        for (i in 0 until 24) {
            step.invoke(breathing, i / 24f)
            if (column.scaleX > peakScale) {
                peakScale = column.scaleX
                peakTypeface = name.typeface
            }
            // Lay the screen out again, as Android does before every frame on a phone
            root.measure(
                View.MeasureSpec.makeMeasureSpec(root.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(root.height, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, root.width, root.height)
            val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(Color.BLACK); root.draw(this) }
            File(dir, "f%02d.png".format(i)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue("screen should grow a little at the peak, was $peakScale", peakScale > 1.005f && peakScale < 1.02f)
        assertTrue("text should be bolder at the peak", (peakTypeface?.weight ?: 0) > 400)

        // Unplugged: back to normal
        battery(context, charging = false)
        looper.idleFor(Duration.ofMillis(300))
        assertEquals(1f, column.scaleX)
        assertNotEquals(peakTypeface, name.typeface)

        // Close the screen properly so nothing keeps running into the next test
        controller.pause().stop().destroy()
        looper.idle()
    }
}
