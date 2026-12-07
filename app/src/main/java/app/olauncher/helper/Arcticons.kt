package app.olauncher.helper

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG

/**
 * About 500 line icons for popular apps from Arcticons (CC BY-SA 4.0, by Donnnno and the
 * Arcticons contributors), built into Noir. See assets/arcticons/README.txt.
 */
object Arcticons {

    private const val DIR = "arcticons"

    @Volatile
    private var map: Map<String, String>? = null
    private val cache = LruCache<String, SVG>(64)

    private fun map(context: Context): Map<String, String> = map ?: synchronized(this) {
        map ?: runCatching {
            context.assets.open("$DIR/map.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val parts = line.trim().split(" ")
                    if (parts.size == 2) parts[0] to parts[1] else null
                }.toMap()
            }
        }.getOrDefault(emptyMap()).also { map = it }
    }

    fun has(context: Context, packageName: String) = map(context).containsKey(packageName)

    fun icon(context: Context, packageName: String): Drawable? {
        val name = map(context)[packageName] ?: return null
        return asset(context, "$DIR/$name.svg")
    }

    /** Noir's own icon drawn with a thin line, so it matches Arcticons next to it */
    fun noirThin(context: Context, name: String): Drawable? = asset(context, "noir_thin/$name.svg")

    private fun asset(context: Context, path: String): Drawable? {
        val svg = cache.get(path) ?: runCatching {
            context.assets.open(path).use { SVG.getFromInputStream(it) }
        }.getOrNull()?.also { cache.put(path, it) } ?: return null
        return SvgDrawable(context, svg)
    }

    /** Draws the SVG into its bounds; a color filter (e.g. the light theme) applies to the whole icon */
    private class SvgDrawable(context: Context, private val svg: SVG) : Drawable() {
        private val density = context.resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val viewPort = RectF()

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty) return
            val size = minOf(b.width(), b.height()).toFloat()
            viewPort.set(b.exactCenterX() - size / 2, b.exactCenterY() - size / 2, b.exactCenterX() + size / 2, b.exactCenterY() + size / 2)
            // A layer so alpha and color filters reach the whole icon
            val save = canvas.saveLayer(viewPort, paint)
            svg.renderToCanvas(canvas, RenderOptions.create().viewPort(viewPort.left, viewPort.top, viewPort.width(), viewPort.height()))
            canvas.restoreToCount(save)
        }

        override fun getIntrinsicWidth() = (24 * density).toInt()
        override fun getIntrinsicHeight() = (24 * density).toInt()
        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
