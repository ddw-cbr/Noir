package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import app.olauncher.helper.IconPack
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
class IconPackTest {

    private val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }

    @Test
    fun iconSheet() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val apps = listOf(
            "Maps" to "com.google.android.apps.maps", "YouTube" to "com.google.android.youtube",
            "YT Music" to "com.google.android.apps.youtube.music", "Waze" to "com.waze",
            "Chrome" to "com.android.chrome", "Messenger" to "com.facebook.orca", "Viber" to "com.viber.voip",
            "Gallery" to "com.sec.android.gallery3d", "Storytel" to "grit.storytel.app",
            "Phone" to "com.samsung.android.dialer", "Messages" to "com.samsung.android.messaging",
            "Camera" to "com.sec.android.app.camera", "Settings" to "com.android.settings",
            "Calendar" to "com.samsung.android.calendar", "Clock" to "com.sec.android.app.clockpackage",
            "Gmail" to "com.google.android.gm", "Spotify" to "com.spotify.music", "Instagram" to "com.instagram.android",
            "WhatsApp" to "com.whatsapp", "Telegram" to "org.telegram.messenger",
            "Folder" to Constants.FOLDER_PACKAGE_PREFIX + "x", "Банка" to "unknown.bank", "Notes" to "unknown.notes",
            "Contacts" to "com.samsung.android.app.contacts", "Calculator" to "com.sec.android.app.popupcalculator",
            "Keep" to "com.google.android.keep", "Play Store" to "com.android.vending", "Revolut" to "com.revolut.revolut",
            "ChatGPT" to "com.openai.chatgpt", "Netflix" to "com.netflix.mediaclient", "Files" to "com.sec.android.app.myfiles",
            "Glovo" to "com.glovo", "Weather" to "com.sec.android.daemonapp", "Health" to "com.sec.android.app.shealth",
            "Facebook" to "com.facebook.katana", "TikTok" to "com.zhiliaoapp.musically", "Drive" to "com.google.android.apps.docs",
            "Zoom" to "us.zoom.videomeetings", "Kindle" to "com.amazon.kindle", "Wallet" to "com.google.android.apps.walletnfcrel",
            "Xyz" to "com.example.xyz",
        )
        listOf(IconPack.SOURCE_NOIR to "icon_pack.png", IconPack.SOURCE_ARCTICONS to "icon_pack_arcticons.png").forEach { (source, file) ->
        app.olauncher.data.Prefs(context).iconSource = source
        val cell = 220; val icon = 96; val cols = 6
        val rows = (apps.size + cols - 1) / cols
        val bitmap = Bitmap.createBitmap(cell * cols, cell * rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.BLACK) }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 26f; textAlign = Paint.Align.CENTER }
        apps.forEachIndexed { i, (name, pkg) ->
            val x = (i % cols) * cell; val y = (i / cols) * cell
            val d = IconPack.icon(context, pkg, name)
            d.setBounds(x + (cell - icon) / 2, y + 40, x + (cell + icon) / 2, y + 40 + icon)
            d.draw(canvas)
            canvas.drawText(name, x + cell / 2f, y + 180f, label)
        }
        File(dir, file).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun homeWithIconColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.firstSettingsOpen = false
        prefs.hideSetDefaultLauncher = true
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = FolderStore(context)
        val user = android.os.Process.myUserHandle().toString()
        listOf("Chrome", "YT Music", "Messenger", "Viber", "Gallery", "Storytel").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.homeAppsNum = 6
        // Robolectric has no installed apps, so folders fill the icon slots; the last slot stays empty
        listOf("Maps", "YouTube", "Waze").forEachIndexed { i, n ->
            prefs.setHomeApp(Constants.ICON_SLOT_OFFSET + i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.iconAppsNum = 4

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val icons = activity.findViewById<LinearLayout>(R.id.iconAppsLayout)
        val row = activity.findViewById<LinearLayout>(R.id.appsRow)
        assertEquals(android.view.View.VISIBLE, icons.visibility)
        assertEquals("icons on the left half when names are on the right", icons, row.getChildAt(0))
        assertEquals(4, (0 until icons.childCount).count { icons.getChildAt(it).visibility == android.view.View.VISIBLE })
        assertTrue((icons.getChildAt(0) as ImageView).drawable != null)

        val root = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.BLACK); root.draw(this) }
        // Turning the column off hides it but keeps its apps
        prefs.iconColumnEnabled = false
        val again = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(android.view.View.GONE, again.findViewById<LinearLayout>(R.id.iconAppsLayout).visibility)
        assertEquals("Maps", prefs.getAppName(Constants.ICON_SLOT_OFFSET + 1))
        assertEquals(4, prefs.iconAppsNum)

        File(dir, "home_icon_column_layout.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun holdAndDragReordersIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = FolderStore(context)
        val user = android.os.Process.myUserHandle().toString()
        listOf("Maps", "YouTube", "Music", "Waze").forEachIndexed { i, n ->
            prefs.setHomeApp(Constants.ICON_SLOT_OFFSET + i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.iconAppsNum = 4

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(1))
        val icons = activity.findViewById<LinearLayout>(R.id.iconAppsLayout)
        val first = icons.getChildAt(0)
        val step = first.height.toFloat()
        val t = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float) {
            val e = android.view.MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(), action, 10f, y, 0)
            e.setLocation(10f, y)
            first.dispatchTouchEvent(e)
        }
        touch(android.view.MotionEvent.ACTION_DOWN, 10f)
        looper.idleFor(Duration.ofMillis(800)) // hold: the icon is picked up
        touch(android.view.MotionEvent.ACTION_MOVE, 10f + step * 2.1f)
        looper.idleFor(Duration.ofMillis(200))
        touch(android.view.MotionEvent.ACTION_UP, 10f + step * 2.1f)
        looper.idleFor(Duration.ofMillis(300))

        val order = (1..4).map { prefs.getAppName(Constants.ICON_SLOT_OFFSET + it) }
        assertEquals(listOf("YouTube", "Music", "Maps", "Waze"), order)
    }

    @Test
    fun moveSlotUp() {
        val prefs = Prefs(ApplicationProvider.getApplicationContext())
        listOf("A", "B", "C", "D").forEachIndexed { i, n -> prefs.setHomeApp(100 + i + 1, n, "p.$n", "u", "c.$n", false, "") }
        prefs.moveSlot(100, 4, 1)
        assertEquals(listOf("D", "A", "B", "C"), (1..4).map { prefs.getAppName(100 + it) })
        assertEquals("p.D", prefs.getAppPackage(101))
        assertEquals("c.D", prefs.getAppActivityClassName(101))
    }

    @Test
    fun holdAndDragReordersNamedApps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = FolderStore(context)
        val user = android.os.Process.myUserHandle().toString()
        listOf("Chrome", "YT Music", "Messenger", "Viber").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store.create(n).packageKey, user, null, false, "")
        }
        prefs.homeAppsNum = 4

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(1))
        val names = activity.findViewById<LinearLayout>(R.id.homeAppsLayout)
        val last = names.getChildAt(3)
        val step = last.height.toFloat()
        val t = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float) {
            val e = android.view.MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(), action, 50f, y, 0)
            last.dispatchTouchEvent(e)
        }
        // Pick up "Viber" and drag it to the top
        touch(android.view.MotionEvent.ACTION_DOWN, 10f)
        looper.idleFor(Duration.ofMillis(800))
        touch(android.view.MotionEvent.ACTION_MOVE, 10f - step * 3.1f)
        looper.idleFor(Duration.ofMillis(200))
        touch(android.view.MotionEvent.ACTION_UP, 10f - step * 3.1f)
        looper.idleFor(Duration.ofMillis(300))

        assertEquals(listOf("Viber", "Chrome", "YT Music", "Messenger"), (1..4).map { prefs.getAppName(it) })
        assertEquals("Viber", (names.getChildAt(0) as android.widget.TextView).text.toString())
    }
}
