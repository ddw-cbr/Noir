package app.olauncher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import androidx.navigation.findNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Prefs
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
@Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
class WidgetPickerTest {

    private fun provider(context: Context, label: String, preview: Int, w: Int, h: Int): AppWidgetProviderInfo {
        val density = context.resources.displayMetrics.density
        return AppWidgetProviderInfo().apply {
            provider = ComponentName(context.packageName, "test.$label")
            previewImage = preview
            minWidth = (w * density).toInt()
            minHeight = (h * density).toInt()
            this.label = label
            val activity = ActivityInfo().apply {
                packageName = context.packageName
                name = "test.$label"
                nonLocalizedLabel = label
                applicationInfo = ApplicationInfo().apply { packageName = context.packageName }
            }
            AppWidgetProviderInfo::class.java.getDeclaredField("providerInfo").apply { isAccessible = true }.set(this, activity)
        }
    }

    @Test
    fun pickerShowsVisualCards() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        manager.addInstalledProvider(provider(context, "Задачи", R.drawable.noir_icon_calendar, 250, 110))
        manager.addInstalledProvider(provider(context, "Карта", R.drawable.noir_icon_maps, 110, 110))

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(1))
        activity.findNavController(R.id.nav_host_fragment).navigate(R.id.widgetPickerFragment)
        looper.idleFor(Duration.ofSeconds(2))

        // Searching keeps only matching widgets
        val search = (activity.findViewById<android.view.ViewGroup>(R.id.content)).getChildAt(2) as android.widget.EditText
        search.setText("Карта")
        looper.idleFor(Duration.ofMillis(300))
        val items = activity.findViewById<android.view.ViewGroup>(R.id.items)
        fun texts(v: View): List<String> = when (v) {
            is android.widget.TextView -> listOf(v.text.toString())
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
            else -> emptyList()
        }
        val shown = texts(items)
        assertTrue("Карта shown: $shown", "Карта" in shown)
        assertTrue("Задачи hidden: $shown", "Задачи" !in shown)
        search.setText("")
        looper.idleFor(Duration.ofMillis(300))

        val content = activity.findViewById<View>(R.id.content)
        val width = activity.window.decorView.width
        content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
        assertTrue(content.measuredHeight > 0)
        val bitmap = Bitmap.createBitmap(content.measuredWidth, content.measuredHeight, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.BLACK); content.draw(this) }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "widget_picker.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
