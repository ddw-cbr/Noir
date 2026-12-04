package app.olauncher.ui

import android.appwidget.AppWidgetHost
import app.olauncher.data.Prefs

/** Changes to the home screen widget list, shared by the widgets screen and the long-press menu */
object WidgetOps {

    /** Index in the list of the entry holding [id] (the widget itself or the stack it's in) */
    fun indexOf(prefs: Prefs, id: String) = prefs.widgets.indexOfFirst { id in HomeWidgets.stackMembers(it) }

    fun move(prefs: Prefs, id: String, offset: Int) {
        val list = prefs.widgets.toMutableList()
        val index = indexOf(prefs, id)
        val target = index + offset
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        prefs.widgets = list
    }

    /** Removes one widget; inside a stack only that page goes */
    fun remove(prefs: Prefs, host: AppWidgetHost?, id: String) {
        HomeWidgets.systemWidgetId(id)?.let { runCatching { host?.deleteAppWidgetId(it) } }
        val list = prefs.widgets.toMutableList()
        val index = indexOf(prefs, id)
        if (index < 0) return
        val rest = HomeWidgets.stackMembers(list[index]) - id
        if (rest.isEmpty()) list.removeAt(index) else list[index] = HomeWidgets.stackOf(rest)
        prefs.widgets = list
    }

    /** Stacks the entry holding [id] with another entry of the list */
    fun stackWith(prefs: Prefs, id: String, otherIndex: Int) {
        val list = prefs.widgets.toMutableList()
        val index = indexOf(prefs, id)
        if (index < 0 || otherIndex !in list.indices || otherIndex == index) return
        val merged = HomeWidgets.stackOf(HomeWidgets.stackMembers(list[index]) + HomeWidgets.stackMembers(list[otherIndex]))
        list[minOf(index, otherIndex)] = merged
        list.removeAt(maxOf(index, otherIndex))
        prefs.widgets = list
    }

    fun resize(prefs: Prefs, appWidgetId: Int, deltaDp: Int) {
        val current = prefs.getSystemWidgetHeightDp(appWidgetId, 120)
        prefs.setSystemWidgetHeightDp(appWidgetId, (current + deltaDp).coerceIn(48, 600))
    }
}
