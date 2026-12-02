package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.Gravity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Renders home screen previews with the user's setup. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePreviewTest {

    @Test
    @Config(sdk = [34], qualifiers = "en-w392dp-h850dp-xxhdpi")
    fun englishWidgetsAbove() = preview("preview_en_widgets_above", fontId = "system", below = false)

    @Test
    @Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
    fun bulgarianWidgetsBelow() = preview("preview_bg_widgets_below", fontId = "system", below = true)

    @Test
    @Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
    fun bulgarianInter() = preview("preview_bg_inter", fontId = "inter", below = false)

    @Test
    @Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
    fun charging() = preview("preview_bg_charging", fontId = "system", below = false, charging = true)

    private fun preview(name: String, fontId: String, below: Boolean, charging: Boolean = false) {
        // Move the clock to 13:57 so the preview doesn't show 0:00
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofHours(13).plusMinutes(57))
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(
            android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED)
                .putExtra(android.os.BatteryManager.EXTRA_LEVEL, 76)
                .putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
                .putExtra(
                    android.os.BatteryManager.EXTRA_STATUS,
                    if (charging) android.os.BatteryManager.BATTERY_STATUS_CHARGING else android.os.BatteryManager.BATTERY_STATUS_DISCHARGING
                )
        )
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.hideSetDefaultLauncher = true
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        prefs.showStatusBar = true
        prefs.fontId = fontId
        val store = FolderStore(context)
        val apps = listOf("Chrome", "YT Music", "Messenger", "Viber", "Gallery", "Storytel")
        apps.forEachIndexed { i, app ->
            val stand = store.create(app) // stands in for the installed app
            prefs.setHomeApp(i + 1, app, stand.packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        }
        prefs.homeAppsNum = apps.size
        prefs.weatherCity = "Example"
        prefs.weatherLatitude = 0.0f
        prefs.weatherLongitude = 0.0f
        prefs.weatherCacheTime = System.currentTimeMillis()
        prefs.weatherCache = """{"current":{"temperature_2m":7.4,"weather_code":3,"is_day":1},
            "daily":{"time":["2026-11-29","2026-11-30","2026-12-01","2026-12-02","2026-12-03"],
            "weather_code":[3,61,2,0,71],"temperature_2m_max":[8,6,9,11,2],"temperature_2m_min":[1,0,-1,2,-3]}}"""
        prefs.noteText = if (name.contains("_en_")) "Note" else "Бележка"
        prefs.widgets = listOf(HomeWidgets.WEATHER, HomeWidgets.NOTE)
        prefs.widgetPosition = if (below) 1 else 0

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2300)) // mid-rotation
        val root = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.BLACK); root.draw(this) }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        if (charging) {
            // Frames of one rotation for an animated preview
            val ring = activity.findViewById<android.view.View>(app.olauncher.R.id.topBattery)
            val frames = File(dir, "battery_frames").apply { mkdirs() }
            // Robolectric runs "infinite" animations only once, so step the ring's angle by hand
            val progress = ring.javaClass.getDeclaredField("progress").apply { isAccessible = true }
            repeat(24) { i ->
                // 0 -> full over the first 16 frames, then hold, like on the phone
                progress.setFloat(ring, (i / 15f).coerceAtMost(1f))
                val frame = Bitmap.createBitmap(ring.width, ring.height, Bitmap.Config.ARGB_8888)
                Canvas(frame).apply { drawColor(Color.BLACK); ring.draw(this) }
                File(frames, "f%02d.png".format(i)).outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
