package app.olauncher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews

/** Widget host whose views can drop their background while keeping text, icons and colours */
class NoirWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        NoirWidgetHostView(context)
}

class NoirWidgetHostView(context: Context) : AppWidgetHostView(context) {

    /** When on, background layers are removed after every update of the widget */
    var transparentBackground = false
        set(value) {
            field = value
            if (value) post { clearBackground() }
        }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        if (transparentBackground) post { clearBackground() }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Some widgets draw their content late; catch backgrounds that appear afterwards
        if (transparentBackground && changed) post { clearBackground() }
    }

    /**
     * Removes only what is a background: the background of containers, the system background
     * view of Android 12+ widgets, and pictures that cover (nearly) the whole widget.
     * Buttons, chips, icons and text keep their own look.
     */
    fun clearBackground() {
        val area = width.toLong() * height
        if (area <= 0) return
        fun covers(v: View) = v.width.toLong() * v.height >= area * 0.8
        fun walk(v: View, depth: Int) {
            val isSystemBackground = v.id == android.R.id.background
            if (isSystemBackground || v is ViewGroup || covers(v)) {
                if (v.background != null && (v is ViewGroup || covers(v) || isSystemBackground)) v.background = null
            }
            if (v is ImageView && covers(v) && v.contentDescription.isNullOrEmpty()) v.imageAlpha = 0
            if (isSystemBackground && v !is ViewGroup) v.visibility = View.INVISIBLE
            if (v is ViewGroup && depth < 6) for (i in 0 until v.childCount) walk(v.getChildAt(i), depth + 1)
        }
        for (i in 0 until childCount) walk(getChildAt(i), 0)
        invalidate()
    }
}
