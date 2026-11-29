package app.olauncher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the battery ring at a few levels, plain and charging, side by side. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class BatteryRingTest {

    @Test
    fun ringLevels() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val size = (46 * context.resources.displayMetrics.density).toInt()
        val cases = listOf(100 to false, 60 to false, 25 to false, 5 to false, 60 to true)
        val out = Bitmap.createBitmap(size * cases.size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        cases.forEachIndexed { i, (level, charging) ->
            val view = ChargingRingTextView(context).apply {
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = android.view.Gravity.CENTER
                text = "$level%"
                this.level = level
                this.charging = charging
            }
            // Not attached, so set the wave fully on by hand for the charging case
            if (charging) view.javaClass.getDeclaredField("amplitude").apply { isAccessible = true }.setFloat(view, 1f)
            view.measure(View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, size, size)
            canvas.save()
            canvas.translate((i * size).toFloat(), 0f)
            view.draw(canvas)
            canvas.restore()
        }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "battery_ring_levels.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
