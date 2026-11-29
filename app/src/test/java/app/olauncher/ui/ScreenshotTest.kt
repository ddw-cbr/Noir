package app.olauncher.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.Gravity
import android.view.View
import androidx.core.os.bundleOf
import androidx.navigation.findNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.FolderApp
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * Launches the real launcher in Robolectric, walks through the new screens and saves
 * what they look like. Fails if any screen crashes while being created or drawn.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
class ScreenshotTest {

    private lateinit var prefs: Prefs

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs = Prefs(context)
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(
            android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED)
                .putExtra(android.os.BatteryManager.EXTRA_LEVEL, 84)
                .putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        )
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.hideSetDefaultLauncher = true
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        prefs.showStatusBar = true

        // Home apps: folders stand in for apps, Robolectric has no installed launcher activities
        val store = FolderStore(context)
        val names = listOf("Chrome", "YT Music", "Messenger", "Viber", "Gallery", "Storytel")
        names.forEachIndexed { index, name ->
            val folder = store.create(name)
            prefs.setHomeApp(index + 1, name, folder.packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        }
        prefs.homeAppsNum = names.size
        val social = store.create("Социални")
        listOf("Messenger", "Viber", "Instagram", "Телеграм").forEach {
            store.addApp(social.id, FolderApp(it, "pkg.$it", null, "", false, ""))
        }

        prefs.weatherCity = "София"
        prefs.weatherLatitude = 42.6977f
        prefs.weatherLongitude = 23.3219f
        prefs.weatherOnHome = true
        prefs.weatherCacheTime = System.currentTimeMillis()
        prefs.weatherCache = """
            {"current":{"temperature_2m":7.4,"weather_code":3,"is_day":1},
             "daily":{"time":["2026-11-29","2026-11-30","2026-12-01","2026-12-02","2026-12-03"],
             "weather_code":[3,61,2,0,71],
             "temperature_2m_max":[8.1,6.0,9.2,11.4,2.0],
             "temperature_2m_min":[1.2,0.4,-1.0,2.3,-3.5]}}
        """.trimIndent()
        prefs.noteText = "Купи хляб и мляко"
        prefs.widgets = listOf(HomeWidgets.WEATHER, HomeWidgets.ALARM, HomeWidgets.NOTE, HomeWidgets.BATTERY)
    }

    @Test
    fun screens() {
        var activity = launch()
        capture(activity, "1_home")

        navigate(activity, R.id.settingsFragment)
        captureScroll(activity, R.id.scrollLayout, "2_settings")

        navigate(activity, R.id.widgetsFragment)
        captureScroll(activity, R.id.content, "3_widgets")

        navigate(activity, R.id.fontPickerFragment)
        captureScroll(activity, R.id.content, "4_fonts")

        navigate(activity, R.id.foldersFragment)
        capture(activity, "5_folders")

        val social = FolderStore(activity).getAll().first { it.name == "Социални" }
        navigate(activity, R.id.folderFragment, bundleOf(Constants.Key.FOLDER_ID to social.id))
        capture(activity, "6_folder")

        // Another font and widgets below the apps
        prefs.fontId = "comfortaa"
        prefs.widgetPosition = Constants.WidgetPosition.BELOW_APPS
        prefs.homeAlignment = Gravity.START
        prefs.widgets = listOf(HomeWidgets.WEATHER, HomeWidgets.NOTE)
        activity = launch()
        capture(activity, "7_home_font_comfortaa")

        prefs.fontId = "jura"
        prefs.boldFont = false
        prefs.homeAlignment = Gravity.CENTER
        activity = launch()
        capture(activity, "8_home_font_jura")
    }

    private fun launch(): Activity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

    private fun navigate(activity: Activity, destination: Int, args: android.os.Bundle? = null) {
        activity.findNavController(R.id.nav_host_fragment).navigate(destination, args)
        idle()
    }

    private fun capture(activity: Activity, name: String) {
        val view = activity.window.decorView
        save(draw(view, view.width, view.height), name)
    }

    /** Draws a scrolling screen at its full height */
    private fun captureScroll(activity: Activity, contentId: Int, name: String) {
        val content = activity.findViewById<View>(contentId)
        val width = activity.window.decorView.width
        content.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
        save(draw(content, content.measuredWidth, content.measuredHeight), name)
    }

    private fun draw(view: View, width: Int, height: Int): Bitmap {
        assertTrue("$view has no size", width > 0 && height > 0)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK) // the plain black wallpaper
        view.draw(canvas)
        return bitmap
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
