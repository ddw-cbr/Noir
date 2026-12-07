package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.data.Prefs
import app.olauncher.helper.IconPack
import app.olauncher.helper.NoirIcons
import app.olauncher.helper.showIconPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
class IconSourceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = Prefs(context)
    private val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }

    /** An app whose adaptive icon has a monochrome layer: a filled triangle in the middle of the 108 grid */
    private fun installThemedApp(pkg: String) {
        val glyph = Path().apply { moveTo(54f, 32f); lineTo(76f, 74f); lineTo(32f, 74f); close() }
        val mono = ShapeDrawable(PathShape(glyph, 108f, 108f)).apply { paint.color = Color.BLACK }
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), ColorDrawable(Color.BLUE), mono)
        shadowOf(context.packageManager).installPackage(android.content.pm.PackageInfo().apply {
            packageName = pkg
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg; name = pkg }
        })
        shadowOf(context.packageManager).setApplicationIcon(pkg, icon)
    }

    private fun render(d: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 96, 96)
        d.draw(Canvas(bitmap))
        return bitmap
    }

    @Test
    fun knownAppsAndKeywordsGetNoirIcons() {
        assertEquals("globe", IconPack.noirName("com.android.chrome", "Chrome"))
        assertEquals("music", IconPack.noirName("com.google.android.apps.youtube.music", "YT Music"))
        assertEquals("bank", IconPack.noirName("bg.some.mobile", "Моята банка"))
        assertEquals("folder", IconPack.noirName("com.example.files", "Files"))
        assertNull(IconPack.noirName("com.example.profile", "Profile"))
        // Every name the list or the keywords point at is drawn
        assertTrue(NoirIcons.ALL.keys.containsAll(listOf("globe", "music", "chats", "chat", "picture", "maps", "phone", "camera")))
    }

    @Test
    fun monochromeIconIsWhiteAndUsedForUnknownApps() {
        installThemedApp("com.example.unknown")
        val mono = IconPack.monochrome(context, "com.example.unknown")
        assertNotNull(mono)
        val bitmap = render(mono!!)
        // The triangle is drawn in white around the middle
        assertEquals(Color.WHITE, bitmap.getPixel(48, 52) or 0xFF000000.toInt())
        assertEquals(0, Color.alpha(bitmap.getPixel(2, 2)))
        // Noir source: no Noir icon for this app, so its own glyph beats the letter
        prefs.iconSource = IconPack.SOURCE_NOIR
        assertEquals(mono.javaClass, IconPack.icon(context, "com.example.unknown", "Unknown").javaClass)
    }

    @Test
    fun sourceAndOverrides() {
        installThemedApp("com.android.chrome")
        prefs.iconSource = IconPack.SOURCE_NOIR
        val noirClass = IconPack.noir(context, "globe")!!.javaClass
        assertEquals(noirClass, IconPack.icon(context, "com.android.chrome", "Chrome").javaClass)

        prefs.iconSource = IconPack.SOURCE_APP
        val monoClass = IconPack.monochrome(context, "com.android.chrome")!!.javaClass
        assertEquals(monoClass, IconPack.icon(context, "com.android.chrome", "Chrome").javaClass)

        // A choice for one app wins over the source
        prefs.setIconOverride("com.android.chrome", IconPack.OVERRIDE_NOIR_PREFIX + "compass")
        assertEquals(noirClass, IconPack.icon(context, "com.android.chrome", "Chrome").javaClass)
        prefs.setIconOverride("com.android.chrome", IconPack.OVERRIDE_LETTER)
        assertEquals("LetterIcon", IconPack.icon(context, "com.android.chrome", "Chrome").javaClass.simpleName)
        prefs.setIconOverride("com.android.chrome", null)
        assertEquals(monoClass, IconPack.icon(context, "com.android.chrome", "Chrome").javaClass)
        prefs.iconSource = IconPack.SOURCE_NOIR
    }

    @Test
    fun builtInArcticonsAreTheDefault() {
        assertEquals(IconPack.SOURCE_ARCTICONS, prefs.iconSource)
        val icon = app.olauncher.helper.Arcticons.icon(context, "com.android.chrome")
        assertNotNull(icon)
        assertEquals(icon!!.javaClass, IconPack.icon(context, "com.android.chrome", "Chrome").javaClass)
        val bitmap = render(icon)
        var white = 0
        for (x in 0 until 96) for (y in 0 until 96) if (Color.alpha(bitmap.getPixel(x, y)) > 128) white++
        assertTrue("drawn: $white", white in 100..3000) // thin lines, not a filled shape
        // No Arcticons icon: Noir's own, drawn thin to match
        assertEquals(app.olauncher.helper.Arcticons.noirThin(context, "bank")!!.javaClass,
            IconPack.icon(context, "bg.example.app", "Моята банка").javaClass)
        assertTrue(context.assets.list("noir_thin")!!.size >= NoirIcons.ALL.size)
        // Every mapped icon exists
        val names = context.assets.open("arcticons/map.txt").bufferedReader().readLines().map { it.split(" ")[1] }.toSet()
        val files = context.assets.list("arcticons")!!.toSet()
        assertTrue(names.size > 450)
        names.forEach { assertTrue(it, "$it.svg" in files) }
    }

    @Test
    fun pickerShowsEveryIcon() {
        installThemedApp("com.android.chrome")
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            var picked: String? = "none"
            val dialog = activity.showIconPicker("com.android.chrome", "Chrome") { picked = it }
            shadowOf(Looper.getMainLooper()).idle()
            fun findGrid(v: View): GridLayout? = when (v) {
                is GridLayout -> v
                is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { findGrid(v.getChildAt(it)) }
                else -> null
            }
            val root = dialog.window!!.decorView
            val grid = findGrid(root)!!
            // Auto, Arcticons, app, letter + every Noir icon
            assertEquals(4 + NoirIcons.ALL.size, grid.childCount)
            assertEquals("Arcticons", grid.getChildAt(1).contentDescription)
            // The suggested Noir icon comes right after the special ones
            assertEquals("globe", grid.getChildAt(4).contentDescription)

            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.AT_MOST))
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            val bitmap = Bitmap.createBitmap(root.measuredWidth, root.measuredHeight, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply { drawColor(Color.BLACK); root.draw(this) }
            File(dir, "icon_picker.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

            grid.getChildAt(4).performClick()
            assertEquals(IconPack.OVERRIDE_NOIR_PREFIX + "globe", picked)
        }
    }
}
