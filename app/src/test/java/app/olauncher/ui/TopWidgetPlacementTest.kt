package app.olauncher.ui

import android.content.Context
import android.graphics.Rect
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xxhdpi")
class TopWidgetPlacementTest {

    private fun layout(note: String): Triple<Rect, Rect, Rect> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = FolderStore(context)
        listOf("Chrome", "YT Music", "Messenger", "Viber", "Gallery", "Storytel").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store.create(n).packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        }
        prefs.homeAppsNum = 6
        prefs.noteText = note
        prefs.widgets = listOf(HomeWidgets.NOTE)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val a = controller.get()
        val root = a.findViewById<View>(R.id.mainLayout) as android.view.ViewGroup
        fun rect(v: View) = Rect().also { v.getDrawingRect(it); root.offsetDescendantRectToMyCoords(v, it); it.offset(0, v.translationY.toInt()) }
        val widget = rect(a.findViewById(R.id.widgetsTop))
        val firstApp = rect(a.findViewById<LinearLayout>(R.id.homeAppsLayout).getChildAt(0))
        val date = rect(a.findViewById(R.id.dateTimeLayout))
        controller.pause().stop().destroy()
        return Triple(date, widget, firstApp)
    }

    @Test
    fun bigWidgetPushesAppsDown() {
        val (_, widget, firstApp) = layout((1..12).joinToString("\n") { "Ред $it" })
        assertTrue("widget ${widget.bottom} must end above the first app ${firstApp.top}", widget.bottom <= firstApp.top)
    }

    @Test
    fun smallWidgetSitsInTheMiddle() {
        val (date, widget, firstApp) = layout("Бележка")
        val above = widget.top - date.bottom
        val below = firstApp.top - widget.bottom
        assertTrue("gaps above ($above) and below ($below) should match", abs(above - below) <= 4)
    }
}
