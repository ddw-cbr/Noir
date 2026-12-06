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

    /**
     * New widgets go into the carousel instead of piling up below: they join the first stack on the
     * home screen, or the first widget if there's no stack yet. The new page is the one shown.
     */
    fun addToCarousel(prefs: Prefs, id: String) {
        val list = prefs.widgets.toMutableList()
        val index = list.indexOfFirst { HomeWidgets.isStack(it) }.takeIf { it >= 0 } ?: if (list.isEmpty()) -1 else 0
        if (index < 0) {
            prefs.widgets = listOf(id)
            return
        }
        val members = HomeWidgets.stackMembers(list[index]).filterNot { it == id } + id
        list[index] = HomeWidgets.stackOf(members)
        prefs.widgets = list
        prefs.putInt(HomeWidgets.stackPageKey(members), members.lastIndex)
    }

    /** Takes one widget out of its stack and puts it on its own right under the stack */
    fun takeOutOfStack(prefs: Prefs, id: String) {
        val list = prefs.widgets.toMutableList()
        val index = indexOf(prefs, id)
        if (index < 0 || !HomeWidgets.isStack(list[index])) return
        val rest = HomeWidgets.stackMembers(list[index]) - id
        list[index] = HomeWidgets.stackOf(rest)
        list.add(index + 1, id)
        prefs.widgets = list
    }

    fun resize(prefs: Prefs, appWidgetId: Int, deltaDp: Int) {
        val current = prefs.getSystemWidgetHeightDp(appWidgetId, 120)
        prefs.setSystemWidgetHeightDp(appWidgetId, (current + deltaDp).coerceIn(48, 600))
    }
}
