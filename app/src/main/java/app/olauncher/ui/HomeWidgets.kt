package app.olauncher.ui

import android.Manifest
import android.app.AlarmManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.helper.FontManager
import app.olauncher.helper.MediaListenerService
import app.olauncher.helper.WeatherRepository
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Date

/**
 * Minimal, text only home screen widgets, plus hosting of regular Android widgets.
 * Built-in widget ids: weather, calendar, battery, music, alarm, note. System widgets: "sys:<appWidgetId>".
 */
class HomeWidgets(
    private val context: Context,
    private val prefs: Prefs,
    private val appWidgetHost: AppWidgetHost?,
    private val listener: Listener,
) {

    interface Listener {
        /** A touch listener that keeps home screen swipes working on top of the widget */
        fun touchListener(view: View, onTap: () -> Unit): View.OnTouchListener = touchListener(view, onTap, null)
        fun touchListener(view: View, onTap: () -> Unit, onLongPress: (() -> Unit)?): View.OnTouchListener

        /** Long press on a widget: its options */
        fun onWidgetLongPress(id: String) {}
        fun onWidgetAction(action: Action)

        /** Sign in, add, complete, next list or open the app for a task widget */
        fun onTaskAction(action: TaskAction) {}
    }

    sealed class TaskAction(val provider: app.olauncher.tasks.TaskProvider) {
        class SignIn(p: app.olauncher.tasks.TaskProvider) : TaskAction(p)
        class Add(p: app.olauncher.tasks.TaskProvider) : TaskAction(p)
        class Complete(p: app.olauncher.tasks.TaskProvider, val taskId: String) : TaskAction(p)
        class NextList(p: app.olauncher.tasks.TaskProvider) : TaskAction(p)
        class OpenApp(p: app.olauncher.tasks.TaskProvider) : TaskAction(p)
    }

    enum class Action { WEATHER, WEATHER_SETUP, CALENDAR, CALENDAR_PERMISSION, CLOCK, BATTERY, MUSIC_PERMISSION, NOTE }

    companion object {
        const val WEATHER = "weather"
        const val CALENDAR = "calendar"
        const val BATTERY = "battery"
        const val MUSIC = "music"
        const val ALARM = "alarm"
        const val NOTE = "note"
        const val SYSTEM_PREFIX = "sys:"
        /** Several widgets in one swipeable spot: "stack:weather|sys:12|note" */
        const val STACK_PREFIX = "stack:"

        fun isStack(id: String) = id.startsWith(STACK_PREFIX)
        fun stackMembers(id: String): List<String> =
            if (isStack(id)) id.removePrefix(STACK_PREFIX).split("|").filter { it.isNotBlank() } else listOf(id)

        fun stackOf(members: List<String>): String = members.singleOrNull() ?: (STACK_PREFIX + members.joinToString("|"))

        /** Every single widget, with stacks opened up */
        fun allMembers(widgets: List<String>) = widgets.flatMap { stackMembers(it) }
        const val GTASKS = "gtasks"
        const val MSTODO = "mstodo"
        val BUILT_IN = if (app.olauncher.BuildConfig.LITE) listOf(WEATHER, CALENDAR, GTASKS, MSTODO, ALARM, BATTERY, NOTE)
        else listOf(WEATHER, CALENDAR, GTASKS, MSTODO, MUSIC, ALARM, BATTERY, NOTE)
        private const val MAX_TASKS = 4

        fun systemWidgetId(id: String): Int? =
            if (id.startsWith(SYSTEM_PREFIX)) id.removePrefix(SYSTEM_PREFIX).toIntOrNull() else null

        fun label(context: Context, id: String): String {
            if (isStack(id)) return context.getString(R.string.stack) + ": " +
                    stackMembers(id).joinToString(" + ") { label(context, it) }
            systemWidgetId(id)?.let { widgetId ->
                val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)
                return info?.loadLabel(context.packageManager) ?: context.getString(R.string.widget_missing)
            }
            return context.getString(
                when (id) {
                    WEATHER -> R.string.widget_weather
                    GTASKS -> R.string.widget_google_tasks
                    MSTODO -> R.string.widget_ms_todo
                    CALENDAR -> R.string.widget_calendar
                    BATTERY -> R.string.widget_battery
                    MUSIC -> R.string.widget_music
                    ALARM -> R.string.widget_alarm
                    else -> R.string.widget_note
                }
            )
        }

        fun colorFilterPaint(style: Int): Paint? {
            val matrix = when (style) {
                Constants.SystemWidgetStyle.MONOCHROME -> ColorMatrix().apply { setSaturation(0f) }
                Constants.SystemWidgetStyle.MONOCHROME_INVERTED -> ColorMatrix(
                    floatArrayOf(
                        -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                        -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                        -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )

                else -> return null
            }
            return Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        }
    }

    private val textWidgets = HashMap<String, LinearLayout>()
    private var gravity = android.view.Gravity.START
    private var batteryReceiver: BroadcastReceiver? = null
    private var mediaController: MediaController? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = updateMusic()
        override fun onPlaybackStateChanged(state: PlaybackState?) = updateMusic()
        override fun onSessionDestroyed() = updateMediaController()
    }

    fun build(container: LinearLayout, gravity: Int) {
        this.gravity = gravity
        container.removeAllViews()
        textWidgets.clear()
        for (stored in prefs.widgets) {
            // Task widgets can be switched off without losing their place or sign-in
            val members = stackMembers(stored).filter { prefs.tasksOnHome || (it != GTASKS && it != MSTODO) }
            if (members.isEmpty()) continue
            val id = stackOf(members)
            if (isStack(id)) {
                buildStack(id, container)?.let { container.addView(it) }
                continue
            }
            val systemId = systemWidgetId(id)
            val view = if (systemId != null) buildSystemWidget(systemId, container) else buildTextWidget(id)
            view?.let { container.addView(it) }
        }
        container.visibility = if (container.childCount > 0) View.VISIBLE else View.GONE
    }

    fun start() {
        if (textWidgets.containsKey(BATTERY) && batteryReceiver == null) {
            batteryReceiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) = updateBattery(intent)
            }
            ContextCompat.registerReceiver(
                context, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        if (textWidgets.containsKey(MUSIC)) startMedia()
        refresh()
    }

    fun stop() {
        batteryReceiver?.let { runCatching { context.unregisterReceiver(it) } }
        batteryReceiver = null
        stopMedia()
    }

    fun refresh() {
        updateTasks(app.olauncher.tasks.TaskProvider.GOOGLE)
        updateTasks(app.olauncher.tasks.TaskProvider.MICROSOFT)
        updateWeather()
        updateCalendar()
        updateAlarm()
        updateNote()
        updateMusic()
    }

    fun hasWidget(id: String) = textWidgets.containsKey(id)

    // ---------- Views ----------

    /** Placeholder page for a stacked widget that couldn't be loaded */
    private fun missingPage(id: String): View = secondaryText(
        "${label(context, id)}  ·  " + context.getString(R.string.widget_missing_hint)
    ).apply {
        setPadding(0, 12.dpToPx(), 0, 12.dpToPx())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnTouchListener(listener.touchListener(this, {}) { listener.onWidgetLongPress(id) })
    }

    /** A swipeable stack with page dots under it */
    private fun buildStack(id: String, container: LinearLayout): View? {
        val pages = stackMembers(id).mapNotNull { member ->
            val systemId = systemWidgetId(member)
            // A widget that can't be shown keeps its page, so the stack still swipes and says what's wrong
            ((if (systemId != null) buildSystemWidget(systemId, container) else buildTextWidget(member))
                ?: missingPage(member)).let { widget ->
                // Each page sits in its own holder: the stack shows and hides the holder, so a widget
                // that makes itself visible when it refreshes can't show through on another page
                val height = widget.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
                widget.layoutParams = android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
                android.widget.FrameLayout(context).apply {
                    layoutParams = android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(widget)
                }
            }
        }
        if (pages.isEmpty()) return null
        val key = "STACK_PAGE_" + stackMembers(id).sorted().joinToString("|")
        val stack = WidgetStackView(context)
        pages.forEach { stack.addView(it) }
        stack.setPage(prefs.getInt(key, 0))
        val dots = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            this.gravity = this@HomeWidgets.gravity
            setPadding(0, 6.dpToPx(), 0, 0)
            visibility = if (pages.size > 1) View.VISIBLE else View.GONE
        }
        fun updateDots(current: Int) {
            dots.removeAllViews()
            repeat(pages.size) { i ->
                dots.addView(View(context).apply {
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(context.getColorFromAttr(R.attr.primaryColor))
                    }
                    alpha = if (i == current) 1f else 0.3f
                    layoutParams = LinearLayout.LayoutParams(5.dpToPx(), 5.dpToPx()).apply {
                        marginStart = 3.dpToPx()
                        marginEnd = 3.dpToPx()
                    }
                })
            }
        }
        updateDots(stack.current)
        stack.onPageChanged = { page ->
            prefs.putInt(key, page)
            updateDots(page)
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = 8.dpToPx()
                bottomMargin = 8.dpToPx()
            }
            addView(stack, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(dots, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun buildTextWidget(id: String): View? {
        if (id !in BUILT_IN) return null
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            this.gravity = this@HomeWidgets.gravity
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, 8.dpToPx(), 0, 8.dpToPx())
        }
        val action = when (id) {
            WEATHER -> Action.WEATHER
            CALENDAR -> Action.CALENDAR
            BATTERY -> Action.BATTERY
            ALARM -> Action.CLOCK
            NOTE -> Action.NOTE
            else -> null // task widgets handle touches per line
        }
        if (action != null) layout.setOnTouchListener(listener.touchListener(layout, { onTap(id, action) }, { listener.onWidgetLongPress(id) }))
        else layout.setOnTouchListener(listener.touchListener(layout, {}, { listener.onWidgetLongPress(id) }))
        layout.alpha = prefs.getWidgetOpacity(id) / 100f
        textWidgets[id] = layout
        return layout
    }

    // ---------- Tasks (Google Tasks / Microsoft To Do) ----------

    /** Draws a task widget from the cache; network refreshes happen outside and call this again */
    fun updateTasks(provider: app.olauncher.tasks.TaskProvider) {
        val id = provider.id
        val layout = textWidgets[id] ?: return
        val store = app.olauncher.tasks.AccountsStore(context)
        val name = context.getString(if (provider == app.olauncher.tasks.TaskProvider.GOOGLE) R.string.widget_google_tasks else R.string.widget_ms_todo)
        layout.removeAllViews()
        layout.visibility = View.VISIBLE
        fun tappable(view: TextView, onTap: () -> Unit) = view.apply {
            setOnTouchListener(listener.touchListener(this, onTap) { listener.onWidgetLongPress(id) })
        }
        // Smaller than the other widgets: tasks sit quietly between the clock and the apps
        val dateSize = context.resources.getDimension(R.dimen.date_size)
        fun small(view: TextView, factor: Float) = view.apply { setTextSize(TypedValue.COMPLEX_UNIT_PX, dateSize * factor) }

        if (!store.signedIn(provider)) {
            val needsClientId = provider == app.olauncher.tasks.TaskProvider.MICROSOFT && store.msClientId.isBlank()
            layout.addView(tappable(small(secondaryText(
                "$name  ·  " + context.getString(if (needsClientId) R.string.tasks_needs_setup else R.string.tasks_tap_to_sign_in)
            ), 0.75f)) { listener.onTaskAction(TaskAction.SignIn(provider)) })
            return
        }
        val snapshot = store.cache(provider)
        // Header: list name, tap for the next list
        val title = snapshot?.listTitle ?: name
        layout.addView(tappable(small(secondaryText(if ((snapshot?.lists?.size ?: 0) > 1) "$title  ›" else title), 0.7f).apply {
            setPadding(0, 0, 0, 3.dpToPx())
        }) { listener.onTaskAction(TaskAction.NextList(provider)) })

        if (snapshot == null) {
            layout.addView(secondaryText(context.getString(R.string.weather_loading).substringAfter("· ")))
            return
        }
        if (snapshot.tasks.isEmpty()) layout.addView(small(secondaryText(context.getString(R.string.tasks_all_done)), 0.75f))
        snapshot.tasks.take(MAX_TASKS).forEach { task ->
            val row = small(primaryText(task.title + if (task.recurring) "  ↻" else ""), 0.85f).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                val ring = taskCircle(filled = false)
                val endSide = (this@HomeWidgets.gravity and android.view.Gravity.HORIZONTAL_GRAVITY_MASK).let {
                    it == android.view.Gravity.END || it == android.view.Gravity.RIGHT
                }
                // The circle sits on the outer edge, next to the text
                if (endSide) setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, ring, null)
                else setCompoundDrawablesRelativeWithIntrinsicBounds(ring, null, null, null)
                compoundDrawablePadding = 8.dpToPx()
                setPadding(0, 3.dpToPx(), 0, 3.dpToPx())
            }
            tappable(row) {
                // Tick, strike through and fade out, then tell the server
                val end = row.compoundDrawablesRelative[2] != null
                val done = taskCircle(filled = true)
                if (end) row.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, done, null)
                else row.setCompoundDrawablesRelativeWithIntrinsicBounds(done, null, null, null)
                row.paintFlags = row.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                row.animate().alpha(0f).setStartDelay(350).setDuration(300).withEndAction {
                    listener.onTaskAction(TaskAction.Complete(provider, task.id))
                }.start()
            }
            layout.addView(row)
        }
        if (snapshot.tasks.size > MAX_TASKS) layout.addView(tappable(small(secondaryText(
            context.getString(R.string.tasks_more, snapshot.tasks.size - MAX_TASKS)
        ), 0.7f)) { listener.onTaskAction(TaskAction.OpenApp(provider)) })
        layout.addView(tappable(small(secondaryText(context.getString(R.string.tasks_add)), 0.7f).apply {
            setPadding(0, 4.dpToPx(), 0, 0)
        }) { listener.onTaskAction(TaskAction.Add(provider)) })
    }

    /** Thin circle in the text colour; filled when ticked */
    private fun taskCircle(filled: Boolean) = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.OVAL
        val color = context.getColorFromAttr(R.attr.primaryColor)
        setStroke((1.3f * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), color)
        setColor(if (filled) color else android.graphics.Color.TRANSPARENT)
        val size = 10.dpToPx()
        setSize(size, size)
        setBounds(0, 0, size, size)
    }

    private fun onTap(id: String, defaultAction: Action) {
        when (id) {
            WEATHER -> listener.onWidgetAction(if (prefs.hasWeatherLocation) Action.WEATHER else Action.WEATHER_SETUP)
            CALENDAR -> listener.onWidgetAction(if (hasCalendarPermission()) Action.CALENDAR else Action.CALENDAR_PERMISSION)
            else -> listener.onWidgetAction(defaultAction)
        }
    }

    private fun buildSystemWidget(appWidgetId: Int, container: LinearLayout): View? {
        val host = appWidgetHost ?: return null
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return null
        return try {
            // Widgets from other apps must be inflated with a plain context: the activity's inflater
            // swaps views for AppCompat/font-aware ones, which widgets reject ("Couldn't add widget")
            val widgetContext = android.view.ContextThemeWrapper(
                context.applicationContext, android.R.style.Theme_DeviceDefault
            )
            val hostView = host.createView(widgetContext, appWidgetId, info)
            val defaultHeight = (info.minHeight / context.resources.displayMetrics.density).toInt().coerceAtLeast(60)
            val heightDp = prefs.getSystemWidgetHeightDp(appWidgetId, defaultHeight)
            hostView.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightDp.dpToPx()).apply {
                topMargin = 8.dpToPx()
                bottomMargin = 8.dpToPx()
            }
            val widthDp = (container.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt() - 48
            @Suppress("DEPRECATION")
            hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
            val style = prefs.getSystemWidgetStyle(appWidgetId)
            colorFilterPaint(style)?.let {
                hostView.setLayerType(View.LAYER_TYPE_HARDWARE, it)
            }
            // Background visibility: the slider value, or 0 % for the older "transparent" style
            val transparentStyle = style == Constants.SystemWidgetStyle.TRANSPARENT || style == Constants.SystemWidgetStyle.TRANSPARENT_INVERTED
            val background = prefs.getWidgetBackground(SYSTEM_PREFIX + appWidgetId).takeIf { it >= 0 } ?: if (transparentStyle) 0 else 100
            (hostView as? NoirWidgetHostView)?.backgroundPercent = background
            hostView.alpha = prefs.getWidgetOpacity(SYSTEM_PREFIX + appWidgetId) / 100f
            // The widget only knows taps; the frame around it notices a long press
            val params = hostView.layoutParams
            hostView.layoutParams = android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, params.height)
            LongPressFrame(context) { listener.onWidgetLongPress(SYSTEM_PREFIX + appWidgetId) }.apply {
                layoutParams = params
                addView(hostView)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun primaryText(text: CharSequence): TextView = TextView(context, null, 0, R.style.TextDefault).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_PX, context.resources.getDimension(R.dimen.date_size) * 1.15f)
        gravity = this@HomeWidgets.gravity
        includeFontPadding = false
        setPadding(0, 2.dpToPx(), 0, 2.dpToPx())
        typeface = android.graphics.Typeface.create(
            if (prefs.boldFont) "sans-serif" else "sans-serif-light", android.graphics.Typeface.NORMAL
        )
        FontManager.apply(this, prefs)
    }

    private fun secondaryText(text: CharSequence): TextView = TextView(context, null, 0, R.style.TextDefault).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_PX, context.resources.getDimension(R.dimen.date_size) * 0.85f)
        gravity = this@HomeWidgets.gravity
        setTextColor(context.getColorFromAttr(R.attr.primaryColorTrans80))
        includeFontPadding = false
        setPadding(0, 2.dpToPx(), 0, 2.dpToPx())
        FontManager.apply(this, prefs)
    }

    private fun setLines(id: String, vararg lines: TextView) {
        val layout = textWidgets[id] ?: return
        layout.removeAllViews()
        lines.forEach { layout.addView(it) }
        layout.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
    }

    // ---------- Weather ----------

    fun updateWeather() {
        if (!textWidgets.containsKey(WEATHER)) return
        if (!prefs.hasWeatherLocation) {
            setLines(WEATHER, secondaryText(context.getString(R.string.weather_tap_to_set_location)))
            return
        }
        val weather = WeatherRepository.cached(context)
        if (weather == null) {
            setLines(WEATHER, secondaryText(context.getString(R.string.weather_loading)))
            return
        }
        // Just the temperature, nothing more
        setLines(WEATHER, primaryText("${weather.temperature}°"))
    }

    // ---------- Calendar ----------

    private fun hasCalendarPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun updateCalendar() {
        if (!textWidgets.containsKey(CALENDAR)) return
        if (!hasCalendarPermission()) {
            setLines(CALENDAR, secondaryText(context.getString(R.string.calendar_tap_to_allow)))
            return
        }
        val events = try {
            queryEvents()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
        if (events.isEmpty()) {
            setLines(CALENDAR, secondaryText(context.getString(R.string.calendar_no_events)))
            return
        }
        setLines(CALENDAR, *events.map { (whenText, title) -> primaryText("$whenText  ·  $title") }.toTypedArray())
    }

    private fun queryEvents(): List<Pair<String, String>> {
        val now = System.currentTimeMillis()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now)
        ContentUris.appendId(builder, now + 7 * Constants.ONE_DAY_IN_MILLIS)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        val result = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(
            builder.build(), projection,
            "${CalendarContract.Instances.VISIBLE} = 1", null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext() && result.size < 3) {
                val title = cursor.getString(0).orEmpty().ifBlank { context.getString(R.string.calendar_untitled) }
                val begin = cursor.getLong(1)
                val end = cursor.getLong(2)
                val allDay = cursor.getInt(3) == 1
                if (end < now) continue
                result.add(formatEventTime(begin, allDay) to title)
            }
        }
        return result
    }

    private fun formatEventTime(begin: Long, allDay: Boolean): String {
        val today = Calendar.getInstance()
        val event = Calendar.getInstance().apply {
            if (allDay) {
                // All day events are stored in UTC
                val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = begin }
                set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            } else timeInMillis = begin
        }
        val dayDiff = (event.get(Calendar.YEAR) - today.get(Calendar.YEAR)) * 365 +
                event.get(Calendar.DAY_OF_YEAR) - today.get(Calendar.DAY_OF_YEAR)
        val day = when {
            dayDiff <= 0 -> context.getString(R.string.today)
            dayDiff == 1 -> context.getString(R.string.tomorrow)
            else -> DateFormatSymbols.getInstance().shortWeekdays[event.get(Calendar.DAY_OF_WEEK)].trimEnd('.')
        }
        val time = if (allDay) context.getString(R.string.all_day)
        else DateFormat.getTimeFormat(context).format(Date(begin))
        return "$day $time"
    }

    // ---------- Battery ----------

    private fun updateBattery(intent: Intent?) {
        if (!textWidgets.containsKey(BATTERY) || intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0) return
        val percent = level * 100 / scale.coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val text = context.getString(R.string.battery_percent, percent) +
                if (charging) "  ·  " + context.getString(R.string.charging) else ""
        setLines(BATTERY, primaryText(text))
    }

    // ---------- Alarm ----------

    private fun updateAlarm() {
        if (!textWidgets.containsKey(ALARM)) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = alarmManager.nextAlarmClock
        if (next == null) {
            setLines(ALARM, secondaryText(context.getString(R.string.no_alarms)))
            return
        }
        val calendar = Calendar.getInstance().apply { timeInMillis = next.triggerTime }
        val day = DateFormatSymbols.getInstance().shortWeekdays[calendar.get(Calendar.DAY_OF_WEEK)].trimEnd('.')
        val time = DateFormat.getTimeFormat(context).format(Date(next.triggerTime))
        setLines(ALARM, primaryText(context.getString(R.string.alarm_at, "$day $time")))
    }

    // ---------- Note ----------

    private fun updateNote() {
        if (!textWidgets.containsKey(NOTE)) return
        val note = prefs.noteText
        if (note.isBlank()) setLines(NOTE, secondaryText(context.getString(R.string.note_tap_to_write)))
        else setLines(NOTE, primaryText(note))
    }

    // ---------- Music ----------

    private fun startMedia() {
        if (!MediaListenerService.isEnabled(context)) return
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            if (sessionsListener == null) {
                sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { updateMediaController() }
                manager.addOnActiveSessionsChangedListener(sessionsListener!!, MediaListenerService.component(context))
            }
            updateMediaController()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopMedia() {
        mediaController?.unregisterCallback(mediaCallback)
        mediaController = null
        sessionsListener?.let {
            runCatching {
                (context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager)
                    .removeOnActiveSessionsChangedListener(it)
            }
        }
        sessionsListener = null
    }

    private fun updateMediaController() {
        val controllers = try {
            (context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager)
                .getActiveSessions(MediaListenerService.component(context))
        } catch (e: Exception) {
            emptyList()
        }
        val chosen = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull { it.metadata != null }
        if (chosen?.sessionToken != mediaController?.sessionToken) {
            mediaController?.unregisterCallback(mediaCallback)
            mediaController = chosen
            chosen?.registerCallback(mediaCallback)
        }
        updateMusic()
    }

    private fun updateMusic() {
        if (!textWidgets.containsKey(MUSIC)) return
        if (!MediaListenerService.isEnabled(context)) {
            setLines(MUSIC, secondaryText(context.getString(R.string.music_tap_to_allow)).apply {
                setOnTouchListener(listener.touchListener(this) { listener.onWidgetAction(Action.MUSIC_PERMISSION) })
            })
            return
        }
        val controller = mediaController
        val metadata = controller?.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (controller == null || title.isNullOrBlank()) {
            setLines(MUSIC) // Nothing playing: stay out of the way
            return
        }
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        val titleView = primaryText(title).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setOnTouchListener(listener.touchListener(this) {
                runCatching { controller.sessionActivity?.send() }
            })
        }
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = this@HomeWidgets.gravity
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            fun control(label: Int, onTap: () -> Unit) = secondaryText(context.getString(label)).apply {
                setPadding(0, 8.dpToPx(), 24.dpToPx(), 8.dpToPx())
                setOnTouchListener(listener.touchListener(this) { runCatching(onTap) })
            }
            addView(control(R.string.music_previous) { controller.transportControls.skipToPrevious() })
            addView(control(if (playing) R.string.music_pause else R.string.music_play) {
                if (playing) controller.transportControls.pause() else controller.transportControls.play()
            })
            addView(control(R.string.music_next) { controller.transportControls.skipToNext() }.apply {
                setPadding(0, 8.dpToPx(), 0, 8.dpToPx())
            })
        }
        val layout = textWidgets[MUSIC] ?: return
        layout.removeAllViews()
        layout.addView(titleView)
        if (!artist.isNullOrBlank()) layout.addView(secondaryText(artist).apply { maxLines = 1 })
        layout.addView(controls)
        layout.visibility = View.VISIBLE
    }
}
