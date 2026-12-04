package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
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
class DockTest {

    @Test
    fun dockShowsTwoRowsAndCanBeSwitchedOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = FolderStore(context)
        val user = android.os.Process.myUserHandle().toString()
        listOf("Chrome", "YT Music", "Messenger", "Viber", "Gallery").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.homeAppsNum = 5
        listOf("Phone", "Camera", "Maps", "Mail", "Music", "Notes", "Clock").forEachIndexed { i, n ->
            prefs.setHomeApp(Constants.DOCK_SLOT_OFFSET + i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.dockAppsNum = 8 // 7 apps and one empty slot

        var controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val dock = controller.get().findViewById<LinearLayout>(R.id.dockLayout)
        assertEquals(View.VISIBLE, dock.visibility)
        assertEquals(2, dock.childCount)
        assertEquals(5, (dock.getChildAt(0) as LinearLayout).childCount)
        assertEquals(3, (dock.getChildAt(1) as LinearLayout).childCount)

        val root = controller.get().window.decorView
        val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(Color.BLACK); root.draw(this) }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "dock.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()

        prefs.dockEnabled = false
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(View.GONE, controller.get().findViewById<LinearLayout>(R.id.dockLayout).visibility)
        assertEquals("Phone", prefs.getAppName(Constants.DOCK_SLOT_OFFSET + 1)) // kept while hidden
        controller.pause().stop().destroy()
    }
}
