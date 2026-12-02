package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.navigation.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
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
class DrawerScrollerTest {

    @Test
    fun slidingOverLettersJumpsToApps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.autoShowKeyboard = false
        val store = FolderStore(context)
        // Folders show up in the app list just like apps
        listOf(
            "Amazon", "Asana", "Bolt", "Calendar", "Camera", "Chrome", "Clock", "Contacts", "Drive", "Duolingo",
            "Files", "Gallery", "Gmail", "Keep", "Maps", "Messenger", "Netflix", "Phone", "Photos", "Revolut",
            "Settings", "Spotify", "Storytel", "Telegram", "Uber", "Viber", "WhatsApp", "YouTube", "YT Music",
            "Банка", "Вайбър", "Глово", "Еконт", "Карти", "Спиди", "Телефон",
        ).forEach { store.create(it) }

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findNavController(R.id.nav_host_fragment).navigate(R.id.appListFragment)
        idle()

        val scroller = activity.findViewById<AlphabetScrollerView>(R.id.alphabetScroller)
        val list = activity.findViewById<RecyclerView>(R.id.recyclerView)
        // The app list loads in the background (and can still hold a previous test's apps); reload and wait
        androidx.lifecycle.ViewModelProvider(activity as androidx.lifecycle.ViewModelStoreOwner)[app.olauncher.MainViewModel::class.java].getAppList()
        for (i in 0 until 80) {
            if (scroller.visibility == android.view.View.VISIBLE && (list.adapter?.itemCount ?: 0) > 30 && list.childCount > 0) break
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            Thread.sleep(20)
        }
        assertEquals(android.view.View.VISIBLE, scroller.visibility)

        // Record the letters the finger picks, on top of the drawer's own handler
        val picked = mutableListOf<String>()
        val original = scroller.onLetterSelected
        scroller.onLetterSelected = { letter ->
            picked += letter
            original?.invoke(letter)
        }

        // Press the edge strip and slide down to roughly "S"
        val x = scroller.width - 10f
        val down = SystemClock.uptimeMillis()
        scroller.dispatchTouchEvent(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, scroller.height * 0.3f, 0))
        idle()
        scroller.dispatchTouchEvent(MotionEvent.obtain(down, down + 100, MotionEvent.ACTION_MOVE, x, scroller.height * 0.55f, 0))
        idle()

        // The jump is applied on the next layout pass
        var first = 0
        for (i in 0 until 20) {
            first = (list.layoutManager as LinearLayoutManager).findFirstVisibleItemPosition()
            if (first > 5) break
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        }
        assertTrue(
            "list should have jumped down, first visible = $first, picked = $picked, " +
                    "items = ${list.adapter?.itemCount}, children = ${list.childCount}, scroller = ${scroller.width}x${scroller.height}",
            first > 5
        )

        val root = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.BLACK); root.draw(this) }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "9_drawer_letters.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}
