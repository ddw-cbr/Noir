package app.olauncher.helper

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs

/**
 * Noir's own thin line icons (original artwork, white on black). These are simple symbols
 * for what an app does, not copies of the apps' logos. Unknown apps get their first letter in a circle.
 */
object IconPack {

    private val icons: Map<String, Int> = buildMap {
        fun map(icon: Int, vararg packages: String) = packages.forEach { put(it, icon) }
        map(R.drawable.noir_icon_maps, "com.google.android.apps.maps")
        map(R.drawable.noir_icon_video, "com.google.android.youtube", "app.revanced.android.youtube")
        map(R.drawable.noir_icon_music, "com.google.android.apps.youtube.music", "app.revanced.android.apps.youtube.music")
        map(R.drawable.noir_icon_car, "com.waze")
        map(R.drawable.noir_icon_globe, "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.brave.browser")
        map(R.drawable.noir_icon_chat, "com.facebook.orca", "com.facebook.mlite")
        map(R.drawable.noir_icon_chats, "com.viber.voip")
        map(
            R.drawable.noir_icon_picture, "com.sec.android.gallery3d", "com.google.android.apps.photos",
            "com.miui.gallery", "com.oneplus.gallery", "com.android.gallery3d"
        )
        map(R.drawable.noir_icon_headphones, "grit.storytel.app", "com.audible.application")
        map(R.drawable.noir_icon_phone, "com.samsung.android.dialer", "com.google.android.dialer", "com.android.dialer")
        map(R.drawable.noir_icon_message, "com.samsung.android.messaging", "com.google.android.apps.messaging", "com.android.mms")
        map(R.drawable.noir_icon_camera, "com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera")
        map(R.drawable.noir_icon_sliders, "com.android.settings")
        map(R.drawable.noir_icon_calendar, "com.samsung.android.calendar", "com.google.android.calendar")
        map(R.drawable.noir_icon_clock, "com.sec.android.app.clockpackage", "com.google.android.deskclock")
        map(R.drawable.noir_icon_mail, "com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook")
        map(R.drawable.noir_icon_bars, "com.spotify.music")
        map(R.drawable.noir_icon_grid, "com.instagram.android")
        map(R.drawable.noir_icon_ticks, "com.whatsapp")
        map(R.drawable.noir_icon_plane, "org.telegram.messenger")
    }

    fun icon(context: Context, packageName: String, label: String): Drawable {
        if (FolderStore.isFolder(packageName)) return ContextCompat.getDrawable(context, R.drawable.noir_icon_folder)!!
        icons[packageName]?.let { return ContextCompat.getDrawable(context, it)!! }
        return LetterIcon(context, label)
    }

    fun emptySlot(context: Context): Drawable = ContextCompat.getDrawable(context, R.drawable.noir_icon_add)!!.mutate().apply { alpha = 90 }

    /** First letter in a thin circle, drawn in the launcher's font */
    private class LetterIcon(context: Context, label: String) : Drawable() {
        private val letter = label.trimStart().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        private val density = context.resources.displayMetrics.density
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFFFFFFF.toInt()
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = FontManager.typeface(context, FontManager.fontById(Prefs(context).fontId), FontManager.Weight.LIGHT)
        }

        override fun draw(canvas: Canvas) {
            val size = minOf(bounds.width(), bounds.height()).toFloat()
            // Same proportions as the vector icons: circle radius 8.5 and line 1.4 on a 24 grid
            val unit = size / 24f
            circle.strokeWidth = 1.4f * unit
            canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), 8.5f * unit, circle)
            text.textSize = 9.5f * unit
            val y = bounds.exactCenterY() - (text.descent() + text.ascent()) / 2f
            canvas.drawText(letter, bounds.exactCenterX(), y, text)
        }

        override fun getIntrinsicWidth() = (24 * density).toInt()
        override fun getIntrinsicHeight() = (24 * density).toInt()
        override fun setAlpha(alpha: Int) {
            circle.alpha = alpha
            text.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            circle.colorFilter = colorFilter
            text.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
