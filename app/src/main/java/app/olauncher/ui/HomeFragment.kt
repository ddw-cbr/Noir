package app.olauncher.ui

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import android.Manifest
import android.provider.Settings
import android.util.TypedValue
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.MainActivity
import app.olauncher.MainViewModel
import app.olauncher.data.FolderStore
import app.olauncher.helper.FontManager
import app.olauncher.helper.WeatherRepository
import app.olauncher.helper.isAccessServiceEnabled
import app.olauncher.helper.openSearch
import app.olauncher.helper.openCallLog
import app.olauncher.helper.openVideoCamera
import app.olauncher.helper.showInputDialog
import app.olauncher.helper.showChoiceDialog
import app.olauncher.helper.showSliderDialog
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentHomeBinding
import app.olauncher.helper.appUsagePermissionGranted
import app.olauncher.helper.dpToPx
import app.olauncher.helper.expandNotificationDrawer
import app.olauncher.helper.getChangedAppTheme
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.getUserHandleFromString
import app.olauncher.helper.isPackageInstalled
import app.olauncher.helper.openAlarmApp
import app.olauncher.helper.openCalendar
import app.olauncher.helper.openCameraApp
import app.olauncher.helper.openDialerApp
import app.olauncher.helper.setPlainWallpaperByTheme
import app.olauncher.helper.showToast
import app.olauncher.listener.OnSwipeTouchListener
import app.olauncher.listener.ViewSwipeTouchListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : BaseFragment(), View.OnClickListener, View.OnLongClickListener {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var deviceManager: DevicePolicyManager

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val homeAppViews = mutableListOf<TextView>()
    private val iconAppViews = mutableListOf<android.widget.ImageView>()
    private val dockViews = mutableListOf<android.widget.ImageView>()
    private var homeWidgets: HomeWidgets? = null

    private var batteryReceiver: android.content.BroadcastReceiver? = null
    private var breathing: BreathingEffect? = null

    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        homeWidgets?.refresh()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = activity?.run {
            ViewModelProvider(this)[MainViewModel::class.java]
        } ?: throw Exception("Invalid Activity")

        deviceManager = context?.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        createHomeAppViews()
        createIconAppViews()
        // Keep the top widgets centred whenever anything moves (apps added, widgets refreshed…)
        val reposition = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> positionTopWidgets() }
        binding.homeColumn.addOnLayoutChangeListener(reposition)
        binding.widgetsTop.addOnLayoutChangeListener(reposition)
        initObservers()
        setHomeAlignment(prefs.homeAlignment)
        initSwipeTouchListener()
        initClickListeners()
        applyClockSize()
        setupWidgets()
    }

    override fun onResume() {
        super.onResume()
        populateHomeScreen(false)
        viewModel.isOlauncherDefault()
        if (prefs.showStatusBar) showStatusBar()
        else hideStatusBar()
        homeWidgets?.start()
        refreshTasks()
        startTopBattery()
        populateWeather()
        if ((prefs.weatherOnHome || homeWidgets?.hasWidget(HomeWidgets.WEATHER) == true)
            && WeatherRepository.isStale(requireContext())
        ) viewModel.refreshWeather()
    }

    override fun onPause() {
        stopTopBattery()
        homeWidgets?.stop()
        super.onPause()
    }

    private fun createHomeAppViews() {
        binding.homeAppsLayout.removeAllViews()
        homeAppViews.clear()
        for (position in 1..Constants.MAX_HOME_APPS) {
            val view = layoutInflater.inflate(R.layout.item_home_app, binding.homeAppsLayout, false) as TextView
            view.id = View.generateViewId()
            view.tag = position.toString()
            binding.homeAppsLayout.addView(view)
            homeAppViews.add(view)
        }
    }

    private fun createIconAppViews() {
        binding.iconAppsLayout.removeAllViews()
        iconAppViews.clear()
        for (position in 1..Constants.MAX_ICON_APPS) {
            val view = layoutInflater.inflate(R.layout.item_icon_app, binding.iconAppsLayout, false) as android.widget.ImageView
            view.id = View.generateViewId()
            // Icon apps live in their own slots after the named ones; launching works the same way
            view.tag = (Constants.ICON_SLOT_OFFSET + position).toString()
            view.layoutParams = (view.layoutParams as LinearLayout.LayoutParams).apply {
                width = resources.getDimensionPixelSize(R.dimen.icon_app_height)
            }
            view.visibility = View.GONE
            binding.iconAppsLayout.addView(view)
            iconAppViews.add(view)
        }
    }

    // ---------- Bottom dock ----------

    private fun populateDock() {
        val b = _binding ?: return
        val count = if (prefs.dockEnabled) prefs.dockAppsNum.coerceIn(0, Constants.MAX_DOCK_APPS) else 0
        b.dockLayout.removeAllViews()
        dockViews.clear()
        b.dockLayout.isVisible = count > 0
        if (count == 0) return
        val cell = 52.dpToPx()
        val pad = 14.dpToPx()
        (1..count).chunked(Constants.DOCK_COLUMNS).forEach { rowPositions ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            rowPositions.forEach { position ->
                val slot = Constants.DOCK_SLOT_OFFSET + position
                val name = prefs.getAppName(slot)
                val packageName = prefs.getAppPackage(slot)
                val exists = name.isNotEmpty() && slotExists(
                    packageName, prefs.getAppUser(slot), prefs.getIsShortcut(slot), prefs.getShortcutId(slot)
                )
                if (!exists && name.isNotEmpty()) prefs.clearHomeApp(slot)
                val icon = android.widget.ImageView(requireContext()).apply {
                    id = View.generateViewId()
                    tag = slot.toString() // tapping launches like any home slot
                    setPadding(pad, pad, pad, pad)
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    contentDescription = if (exists) name else getString(R.string.long_press_to_select_app)
                    setImageDrawable(
                        if (exists) app.olauncher.helper.IconPack.icon(requireContext(), packageName, name)
                        else app.olauncher.helper.IconPack.emptySlot(requireContext())
                    )
                    setOnTouchListener(object : ViewSwipeTouchListener(requireContext(), this) {
                        override fun onSwipeLeft() = performGesture(Constants.Gesture.LEFT)
                        override fun onSwipeRight() = performGesture(Constants.Gesture.RIGHT)
                        override fun onSwipeUp() = performGesture(Constants.Gesture.UP)
                        override fun onSwipeDown() = performGesture(Constants.Gesture.DOWN)
                        override fun onClick(view: View) {
                            if (exists) homeAppClicked(slot) else showDockMenu(position)
                        }

                        override fun onLongClick(view: View) = showDockMenu(position)
                    })
                }
                row.addView(icon, LinearLayout.LayoutParams(cell, cell))
                dockViews += icon
            }
            b.dockLayout.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun showDockMenu(position: Int) {
        val slot = Constants.DOCK_SLOT_OFFSET + position
        if (prefs.getAppName(slot).isEmpty()) {
            showAppList(Constants.dockAppFlag(position), rename = false, includeHiddenApps = true)
            return
        }
        requireContext().showChoiceDialog(
            R.string.app,
            listOf(getString(R.string.change_app), getString(R.string.remove))
        ) { choice ->
            if (choice == 0) showAppList(Constants.dockAppFlag(position), rename = false, includeHiddenApps = true)
            else {
                prefs.clearHomeApp(slot)
                populateDock()
            }
        }
    }

    private fun populateIconApps() {
        val count = if (prefs.iconColumnEnabled) prefs.iconAppsNum.coerceIn(0, Constants.MAX_ICON_APPS) else 0
        binding.iconAppsLayout.isVisible = count > 0
        iconAppViews.forEachIndexed { index, view ->
            val slot = Constants.ICON_SLOT_OFFSET + index + 1
            view.isVisible = index < count
            if (index >= count) return@forEachIndexed
            val name = prefs.getAppName(slot)
            val packageName = prefs.getAppPackage(slot)
            val exists = name.isNotEmpty() && slotExists(
                packageName, prefs.getAppUser(slot), prefs.getIsShortcut(slot), prefs.getShortcutId(slot)
            )
            if (!exists && name.isNotEmpty()) prefs.clearHomeApp(slot)
            view.contentDescription = if (exists) name else getString(R.string.long_press_to_select_app)
            view.setImageDrawable(
                if (exists) app.olauncher.helper.IconPack.icon(requireContext(), packageName, name)
                else app.olauncher.helper.IconPack.emptySlot(requireContext())
            )
        }
    }

    private fun startTopBattery() {
        binding.topBattery.isVisible = false // shown only while charging
        // The battery broadcast drives both the ring and the "breathing" while charging
        if ((!prefs.batteryOnTop && !prefs.breatheWhenCharging) || batteryReceiver != null) return
        if (breathing == null) breathing = BreathingEffect(binding.mainLayout, binding.homeColumn, prefs)
        positionBattery()
        binding.topBattery.color = requireContext().getColorFromAttr(R.attr.primaryColor)
        batteryReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent ?: return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level < 0) return
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                val percent = level * 100 / scale
                _binding?.topBattery?.level = percent
                _binding?.topBattery?.isVisible = charging && prefs.batteryOnTop
                if (_binding != null) breathing?.setCharging(charging)
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            requireContext(), batteryReceiver, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    /** Just under the screen time, on the same side and lined up with its text */
    private fun positionBattery() {
        val side = if (prefs.homeAlignment == Gravity.END) Gravity.START else Gravity.END
        val screenTimeTop = if (prefs.dateTimeVisibility == Constants.DateTime.DATE_ONLY) 45 else 72
        (binding.topBattery.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = Gravity.TOP or side
            // screen time: top margin + 10dp padding + one line of text + a small gap
            topMargin = (screenTimeTop + 10 + 26 + 6).dpToPx()
            marginStart = 20.dpToPx()
            marginEnd = 20.dpToPx()
        }
        binding.topBattery.requestLayout()
    }

    private fun stopTopBattery() {
        breathing?.stop()
        batteryReceiver?.let { runCatching { requireContext().unregisterReceiver(it) } }
        batteryReceiver = null
    }

    private fun applyClockSize() {
        val size = resources.getDimension(R.dimen.time_size) * prefs.clockSizeScale
        binding.clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        FontManager.apply(binding.clock, prefs)
        FontManager.apply(binding.date, prefs)
        FontManager.apply(binding.weather, prefs)
        FontManager.apply(binding.tvScreenTime, prefs)
        binding.topBattery.setOnClickListener { handleWidgetAction(HomeWidgets.Action.BATTERY) }
    }

    // ---------- Widgets ----------

    private fun setupWidgets() {
        homeWidgets?.stop()
        val host = (activity as? MainActivity)?.appWidgetHost
        val widgets = HomeWidgets(requireActivity(), prefs, host, object : HomeWidgets.Listener {
            override fun touchListener(view: View, onTap: () -> Unit, onLongPress: (() -> Unit)?): View.OnTouchListener =
                object : ViewSwipeTouchListener(requireContext(), view) {
                    override fun onSwipeLeft() = performGesture(Constants.Gesture.LEFT)  // finger moves left
                    override fun onSwipeRight() = performGesture(Constants.Gesture.RIGHT)  // finger moves right
                    override fun onSwipeUp() = performGesture(Constants.Gesture.UP)
                    override fun onSwipeDown() = performGesture(Constants.Gesture.DOWN)
                    override fun onClick(view: View) = onTap()
                    override fun onLongClick(view: View) = onLongPress?.invoke() ?: openWidgetSettings()
                }

            override fun onWidgetLongPress(id: String) = showWidgetOptions(id)
            override fun onWidgetAction(action: HomeWidgets.Action) = handleWidgetAction(action)
            override fun onTaskAction(action: HomeWidgets.TaskAction) = handleTaskAction(action)
        })
        homeWidgets = widgets
        val above = prefs.widgetPosition == Constants.WidgetPosition.ABOVE_APPS
        val target = if (above) binding.widgetsTop else binding.widgetsBottom
        val other = if (above) binding.widgetsBottom else binding.widgetsTop
        other.removeAllViews()
        other.visibility = View.GONE
        widgets.build(target, prefs.homeAlignment)
        if (isResumed) widgets.start()
        binding.widgetsTop.post { positionTopWidgets() }
    }

    /**
     * The top widgets are part of the column, so a big widget pushes the apps down.
     * When there is room to spare, the widget is moved to the middle between the date and the first app.
     */
    private fun positionTopWidgets() {
        val b = _binding ?: return
        val widgets = b.widgetsTop
        if (widgets.visibility != View.VISIBLE || widgets.height == 0) return
        val root = b.mainLayout
        fun rect(v: View) = android.graphics.Rect().also { v.getDrawingRect(it); root.offsetDescendantRectToMyCoords(v, it) }
        val firstApp = (homeAppViews + iconAppViews).filter { it.visibility == View.VISIBLE && it.isShown }.minOfOrNull { rect(it).top }
            ?: return run { widgets.translationY = 0f }
        // Where the widget sits in the flow (without translation) and the free space below it
        val widgetTop = rect(widgets).top // layout position; the rect doesn't include translationY
        val widgetBottom = widgetTop + widgets.height
        val free = firstApp - widgetBottom
        val above = widgetTop - (if (b.dateTimeLayout.visibility == View.VISIBLE) rect(b.dateTimeLayout).bottom else b.homeColumn.paddingTop)
        // Move down so the gap above equals the gap below; never up, never into the apps
        widgets.translationY = ((free - above) / 2f).coerceIn(0f, maxOf(0, free).toFloat())
    }

    /** Long press on a widget: style, transparency, size, order, stack, remove */
    private fun showWidgetOptions(id: String) {
        val context = requireContext()
        val systemId = HomeWidgets.systemWidgetId(id)
        val host = (activity as? MainActivity)?.appWidgetHost
        val entries = prefs.widgets
        val index = WidgetOps.indexOf(prefs, id)
        fun done() = viewModel.refreshWidgets()
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        if (systemId != null) actions += getString(R.string.style) to {
            val styles = listOf(
                Constants.SystemWidgetStyle.ORIGINAL to R.string.style_original,
                Constants.SystemWidgetStyle.MONOCHROME to R.string.style_monochrome,
                Constants.SystemWidgetStyle.MONOCHROME_INVERTED to R.string.style_inverted,
            )
            val current = prefs.getSystemWidgetStyle(systemId).let {
                if (it == Constants.SystemWidgetStyle.TRANSPARENT_INVERTED) Constants.SystemWidgetStyle.TRANSPARENT else it
            }
            context.showChoiceDialog(R.string.style, styles.map { (style, label) ->
                (if (style == current) "✓  " else "") + getString(label)
            }) { prefs.setSystemWidgetStyle(systemId, styles[it].first); done() }
        }
        if (systemId != null) {
            val style = prefs.getSystemWidgetStyle(systemId)
            val wasTransparent = style == Constants.SystemWidgetStyle.TRANSPARENT || style == Constants.SystemWidgetStyle.TRANSPARENT_INVERTED
            val background = prefs.getWidgetBackground(id).takeIf { it >= 0 } ?: if (wasTransparent) 0 else 100
            actions += "${getString(R.string.widget_background)}: $background%" to {
                context.showSliderDialog(R.string.widget_background, background, 0, 100, 5) { value ->
                    prefs.setWidgetBackground(id, value)
                    if (wasTransparent) prefs.setSystemWidgetStyle(systemId, Constants.SystemWidgetStyle.ORIGINAL)
                    done()
                }
            }
        }
        actions += "${getString(R.string.opacity)}: ${prefs.getWidgetOpacity(id)}%" to {
            context.showSliderDialog(R.string.opacity, prefs.getWidgetOpacity(id), 10, 100, 5) { value ->
                prefs.setWidgetOpacity(id, value); done()
            }
        }
        if (systemId != null && android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(systemId)?.configure != null)
            actions += getString(R.string.widget_reconfigure) to { (activity as? MainActivity)?.reconfigureWidget(systemId) }
        if (systemId != null) {
            actions += getString(R.string.taller) to { WidgetOps.resize(prefs, systemId, 24); done() }
            actions += getString(R.string.shorter) to { WidgetOps.resize(prefs, systemId, -24); done() }
        }
        if (index > 0) actions += getString(R.string.move_up) to { WidgetOps.move(prefs, id, -1); done() }
        if (index in 0 until entries.size - 1) actions += getString(R.string.move_down) to { WidgetOps.move(prefs, id, 1); done() }
        if (entries.size > 1) actions += getString(R.string.add_to_stack) to {
            val others = entries.withIndex().filter { it.index != index }
            context.showChoiceDialog(R.string.add_to_stack, others.map { HomeWidgets.label(context, it.value) }) {
                WidgetOps.stackWith(prefs, id, others[it].index); done()
            }
        }
        if (id == HomeWidgets.NOTE) actions += getString(R.string.edit) to { handleWidgetAction(HomeWidgets.Action.NOTE) }
        actions += getString(R.string.remove) to { WidgetOps.remove(prefs, host, id); done() }
        actions += getString(R.string.all_widgets) to { openWidgetSettings() }
        context.showChoiceDialog(R.string.widget, actions.map { it.first }) { actions[it].second() }
    }

    private fun openWidgetSettings() {
        try {
            findNavController().navigate(R.id.action_mainFragment_to_widgetsFragment)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handleWidgetAction(action: HomeWidgets.Action) {
        when (action) {
            HomeWidgets.Action.WEATHER -> openWeatherApp()
            HomeWidgets.Action.WEATHER_SETUP -> {
                requireContext().showToast(R.string.weather_choose_city)
                findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
            }

            HomeWidgets.Action.CALENDAR -> openCalendarApp()
            HomeWidgets.Action.CALENDAR_PERMISSION -> calendarPermission.launch(Manifest.permission.READ_CALENDAR)
            HomeWidgets.Action.CLOCK -> openClockApp()
            HomeWidgets.Action.BATTERY -> try {
                startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            } catch (e: Exception) {
                e.printStackTrace()
            }

            HomeWidgets.Action.MUSIC_PERMISSION -> try {
                requireContext().showToast(R.string.music_permission_hint, Toast.LENGTH_LONG)
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: Exception) {
                e.printStackTrace()
            }

            HomeWidgets.Action.NOTE -> requireContext().showInputDialog(
                title = R.string.widget_note,
                hint = R.string.note_hint,
                initial = prefs.noteText,
                multiLine = true,
            ) {
                prefs.noteText = it
                homeWidgets?.refresh()
            }
        }
    }

    // ---------- Tasks ----------

    private val tasksRepository by lazy { app.olauncher.tasks.TasksRepository(requireContext()) }

    /** Refreshes the task widgets on screen that are signed in and out of date */
    private fun refreshTasks(force: Boolean = false) {
        val widgets = homeWidgets ?: return
        app.olauncher.tasks.TaskProvider.entries.forEach { provider ->
            if (!widgets.hasWidget(provider.id) || !tasksRepository.store.signedIn(provider)) return@forEach
            if (!force && !tasksRepository.isStale(provider)) return@forEach
            runTask(provider) { tasksRepository.refresh(provider) }
        }
    }

    private fun runTask(provider: app.olauncher.tasks.TaskProvider, block: suspend () -> Unit) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                block()
            } catch (e: app.olauncher.tasks.AuthRequiredException) {
                if (provider == app.olauncher.tasks.TaskProvider.GOOGLE) tasksRepository.store.googleSignedIn = false
                context?.showToast(R.string.tasks_sign_in_again)
            } catch (e: Exception) {
                e.printStackTrace()
                context?.showToast(R.string.tasks_offline)
            }
            homeWidgets?.updateTasks(provider)
        }
    }

    private fun handleTaskAction(action: HomeWidgets.TaskAction) {
        val provider = action.provider
        when (action) {
            is HomeWidgets.TaskAction.SignIn -> signInTasks(provider)
            is HomeWidgets.TaskAction.Complete -> runTask(provider) { tasksRepository.complete(provider, action.taskId) }
            is HomeWidgets.TaskAction.NextList -> runTask(provider) { tasksRepository.nextList(provider) }
            is HomeWidgets.TaskAction.Add -> requireContext().showInputDialog(
                title = if (provider == app.olauncher.tasks.TaskProvider.GOOGLE) R.string.widget_google_tasks else R.string.widget_ms_todo,
                hint = R.string.tasks_new_hint,
                action = R.string.create,
            ) { title ->
                if (title.isNotBlank()) runTask(provider) { tasksRepository.add(provider, title) }
            }

            is HomeWidgets.TaskAction.OpenApp -> {
                val pkg = if (provider == app.olauncher.tasks.TaskProvider.GOOGLE) "com.google.android.apps.tasks" else "com.microsoft.todos"
                requireContext().packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            }
        }
    }

    private fun signInTasks(provider: app.olauncher.tasks.TaskProvider) {
        when (provider) {
            app.olauncher.tasks.TaskProvider.GOOGLE ->
                app.olauncher.tasks.GoogleAuth.signIn(requireActivity(), Constants.REQUEST_CODE_GOOGLE_TASKS) { ok, error ->
                    if (ok) {
                        tasksRepository.store.googleSignedIn = true
                        refreshTasks(force = true)
                    } else if (error != null) (activity as? MainActivity)?.showSignInError(error)
                }

            app.olauncher.tasks.TaskProvider.MICROSOFT -> {
                if (tasksRepository.store.msClientId.isBlank()) {
                    requireContext().showToast(R.string.tasks_needs_setup, Toast.LENGTH_LONG)
                    findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
                    return
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(tasksRepository.microsoft.signInUrl())))
                } catch (e: Exception) {
                    requireContext().showToast(R.string.tasks_sign_in_failed)
                }
            }
        }
    }

    // ---------- Weather ----------

    private fun populateWeather() {
        val weather = if (prefs.weatherOnHome && prefs.hasWeatherLocation) WeatherRepository.cached(requireContext()) else null
        binding.weather.isVisible = weather != null && prefs.dateTimeVisibility != Constants.DateTime.OFF
        if (weather != null)
            binding.weather.text = "${weather.temperature}°"
    }

    private fun openWeatherApp() {
        if (prefs.weatherAppPackage.isNotBlank())
            launchApp("Weather", prefs.weatherAppPackage, prefs.weatherAppClassName, prefs.weatherAppUser)
        else {
            requireContext().showToast(R.string.weather_updating)
            viewModel.refreshWeather(force = true)
        }
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.lock -> {}
            // Home button for recents feature disabled
            // R.id.recents -> {}
            R.id.clock -> openClockApp()
            R.id.date -> openCalendarApp()
            R.id.setDefaultLauncher -> viewModel.resetLauncherLiveData.call()
            R.id.tvScreenTime -> openScreenTimeDigitalWellbeing()
            R.id.weather -> openWeatherApp()

            else -> {
                try { // Launch app
                    val appLocation = view.tag.toString().toInt()
                    homeAppClicked(appLocation)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun openClockApp() {
        if (prefs.clockAppPackage.isBlank())
            openAlarmApp(requireContext())
        else
            launchApp(
                "Clock",
                prefs.clockAppPackage,
                prefs.clockAppClassName,
                prefs.clockAppUser
            )
    }

    private fun openCalendarApp() {
        if (prefs.calendarAppPackage.isBlank())
            openCalendar(requireContext())
        else
            launchApp(
                "Calendar",
                prefs.calendarAppPackage,
                prefs.calendarAppClassName,
                prefs.calendarAppUser
            )
    }

    override fun onLongClick(view: View): Boolean {
        val iconPosition = iconAppViews.indexOf(view) + 1
        if (iconPosition > 0) {
            showAppList(Constants.iconAppFlag(iconPosition), rename = false, includeHiddenApps = true)
            return true
        }
        val position = homeAppViews.indexOf(view) + 1
        if (position > 0) {
            showAppList(Constants.homeAppFlag(position), prefs.getAppName(position).isNotEmpty(), true)
            return true
        }
        when (view.id) {
            R.id.weather -> {
                showAppList(Constants.FLAG_SET_WEATHER_APP)
                prefs.weatherAppPackage = ""
                prefs.weatherAppClassName = ""
                prefs.weatherAppUser = ""
            }

            R.id.clock -> {
                showAppList(Constants.FLAG_SET_CLOCK_APP)
                prefs.clockAppPackage = ""
                prefs.clockAppClassName = ""
                prefs.clockAppUser = ""
            }

            R.id.date -> {
                showAppList(Constants.FLAG_SET_CALENDAR_APP)
                prefs.calendarAppPackage = ""
                prefs.calendarAppClassName = ""
                prefs.calendarAppUser = ""
            }

            R.id.tvScreenTime -> {
                showAppList(Constants.FLAG_SET_SCREEN_TIME_APP)
                prefs.screenTimeAppPackage = ""
                prefs.screenTimeAppClassName = ""
                prefs.screenTimeAppUser = ""
            }

            R.id.setDefaultLauncher -> {
                prefs.hideSetDefaultLauncher = true
                binding.setDefaultLauncher.visibility = View.GONE
                if (viewModel.isOlauncherDefault.value != true) {
                    requireContext().showToast(R.string.set_as_default_launcher)
                    findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
                }
            }
        }
        return true
    }

    private fun initObservers() {
        if (prefs.firstSettingsOpen) {
            binding.firstRunTips.visibility = View.VISIBLE
            binding.setDefaultLauncher.visibility = View.GONE
        } else binding.firstRunTips.visibility = View.GONE

        viewModel.refreshHome.observe(viewLifecycleOwner) {
            populateHomeScreen(it)
        }
        viewModel.isOlauncherDefault.observe(viewLifecycleOwner, Observer {
            if (it != true) {
                prefs.homeBottomAlignment = false
                setHomeAlignment()
            }
            if (binding.firstRunTips.isVisible) return@Observer
            binding.setDefaultLauncher.isVisible = it.not() && prefs.hideSetDefaultLauncher.not()
        })
        viewModel.homeAppAlignment.observe(viewLifecycleOwner) {
            setHomeAlignment(it)
        }
        viewModel.toggleDateTime.observe(viewLifecycleOwner) {
            populateDateTime()
        }
        viewModel.screenTimeValue.observe(viewLifecycleOwner) {
            it?.let { binding.tvScreenTime.text = it }
        }
        viewModel.weatherUpdated.observe(viewLifecycleOwner) {
            populateWeather()
            homeWidgets?.updateWeather()
        }
        viewModel.refreshWidgets.observe(viewLifecycleOwner) {
            setupWidgets()
            refreshTasks(force = true)
        }
        // Home button for recents feature disabled
        // viewModel.showRecentApps.observe(viewLifecycleOwner) {
        //     binding.recents.performClick()
        // }
    }

    private fun initSwipeTouchListener() {
        val context = requireContext()
        binding.mainLayout.setOnTouchListener(getSwipeGestureListener(context))
        homeAppViews.forEachIndexed { index, view ->
            view.setOnTouchListener(
                SlotDragListener(
                    context, view, index + 1, { homeAppViews }, 0,
                    { prefs.homeAppsNum.coerceIn(0, Constants.MAX_HOME_APPS) }, 1.08f,
                    // Holding still keeps the original behaviour: choose or rename the app
                    onHoldStill = { onLongClick(view) },
                    onMoved = { populateHomeScreen(false) },
                )
            )
        }
        iconAppViews.forEachIndexed { index, view ->
            view.setOnTouchListener(
                SlotDragListener(
                    context, view, index + 1, { iconAppViews }, Constants.ICON_SLOT_OFFSET,
                    { prefs.iconAppsNum.coerceIn(0, Constants.MAX_ICON_APPS) }, 1.25f,
                    onHoldStill = { showIconMenu(index + 1) },
                    onMoved = { populateIconApps() },
                )
            )
        }
    }

    private fun initClickListeners() {
        binding.lock.setOnClickListener(this)
        // Home button for recents feature disabled
        // binding.recents.setOnClickListener(this)
        binding.clock.setOnClickListener(this)
        binding.date.setOnClickListener(this)
        binding.clock.setOnLongClickListener(this)
        binding.date.setOnLongClickListener(this)
        binding.setDefaultLauncher.setOnClickListener(this)
        binding.setDefaultLauncher.setOnLongClickListener(this)
        binding.tvScreenTime.setOnClickListener(this)
        binding.tvScreenTime.setOnLongClickListener(this)
        binding.weather.setOnClickListener(this)
        binding.weather.setOnLongClickListener(this)

        // These fire only on d-pad/keyboard events; touch is consumed by ViewSwipeTouchListener
        (homeAppViews + iconAppViews).forEach {
            it.setOnClickListener(this)
            it.setOnLongClickListener(this)
        }
    }

    private fun setHomeAlignment(horizontalGravity: Int = prefs.homeAlignment) {
        val verticalGravity = if (prefs.homeBottomAlignment) Gravity.BOTTOM else Gravity.CENTER_VERTICAL
        binding.homeAppsLayout.gravity = horizontalGravity or verticalGravity
        binding.dateTimeLayout.gravity = horizontalGravity
        homeAppViews.forEach { it.gravity = horizontalGravity }
        // Icons sit on the other half: on the left when names are on the right, and the other way round
        val iconsOnRight = horizontalGravity == Gravity.START
        val iconSide = if (iconsOnRight) Gravity.END else Gravity.START
        binding.iconAppsLayout.gravity = iconSide or verticalGravity
        iconAppViews.forEach { (it.layoutParams as LinearLayout.LayoutParams).gravity = iconSide }
        binding.appsRow.removeView(binding.iconAppsLayout)
        binding.appsRow.addView(binding.iconAppsLayout, if (iconsOnRight) 1 else 0)
        if (homeWidgets != null) setupWidgets()
        if (_binding != null) positionBattery()
    }

    private fun populateDateTime() {
        binding.dateTimeLayout.isVisible = prefs.dateTimeVisibility != Constants.DateTime.OFF
        binding.clock.isVisible = Constants.DateTime.isTimeVisible(prefs.dateTimeVisibility)
        binding.date.isVisible = Constants.DateTime.isDateVisible(prefs.dateTimeVisibility)

//        var dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
        val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        var dateText = dateFormat.format(Date())

        if (!prefs.showStatusBar) {
            val battery = (requireContext().getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (battery > 0)
                dateText = getString(R.string.day_battery, dateText, battery)
        }
        binding.date.text = dateText.replace(".,", ",")
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun populateScreenTime() {
        if (requireContext().appUsagePermissionGranted().not()) return

        viewModel.getTodaysScreenTime()
        binding.tvScreenTime.visibility = View.VISIBLE

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val horizontalMargin = if (isLandscape) 64.dpToPx() else 10.dpToPx()
        val marginTop = if (isLandscape) {
            if (prefs.dateTimeVisibility == Constants.DateTime.DATE_ONLY) 36.dpToPx() else 56.dpToPx()
        } else {
            if (prefs.dateTimeVisibility == Constants.DateTime.DATE_ONLY) 45.dpToPx() else 72.dpToPx()
        }
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = marginTop
            marginStart = horizontalMargin
            marginEnd = horizontalMargin
            gravity = if (prefs.homeAlignment == Gravity.END) Gravity.START else Gravity.END
        }
        binding.tvScreenTime.layoutParams = params
        binding.tvScreenTime.setPadding(10.dpToPx())
    }

    private fun populateHomeScreen(appCountUpdated: Boolean) {
        if (appCountUpdated) hideHomeApps()
        populateDateTime()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            populateScreenTime()

        populateIconApps()
        populateDock()
        val homeAppsNum = prefs.homeAppsNum.coerceAtMost(Constants.MAX_HOME_APPS)
        for (position in 1..homeAppsNum) {
            val view = homeAppViews[position - 1]
            view.visibility = View.VISIBLE
            if (!setHomeAppText(
                    view,
                    prefs.getAppName(position),
                    prefs.getAppPackage(position),
                    prefs.getAppUser(position),
                    prefs.getIsShortcut(position),
                    prefs.getShortcutId(position)
                )
            ) prefs.clearHomeApp(position)
        }
    }

    /** Whether the app, shortcut or folder in a slot still exists */
    private fun slotExists(packageName: String, userString: String, isShortcut: Boolean, shortcutId: String?): Boolean {
        if (FolderStore.isFolder(packageName))
            return FolderStore(requireContext()).get(FolderStore.folderId(packageName)) != null
        val userHandle = getUserHandleFromString(requireContext(), userString)
        if (isShortcut) {
            val launcherApps = requireContext().getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            }
            return try {
                launcherApps.getShortcuts(query, userHandle)?.any { it.id == shortcutId } == true
            } catch (e: Exception) {
                false
            }
        }
        return isPackageInstalled(requireContext(), packageName, userString)
    }

    private fun setHomeAppText(
        textView: TextView,
        appName: String,
        packageName: String,
        userString: String,
        isShortcut: Boolean,
        shortcutId: String?,
    ): Boolean {
        if (FolderStore.isFolder(packageName)) {
            val exists = FolderStore(requireContext()).get(FolderStore.folderId(packageName)) != null
            textView.text = if (exists) appName else ""
            return exists
        }

        // Get user handle for the app/shortcut
        val userHandle = getUserHandleFromString(requireContext(), userString)

        // If it's a shortcut, verify it still exists
        if (isShortcut) {
            val launcherApps = requireContext().getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

            // Query for the specific shortcut
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            }

            try {
                val shortcuts = launcherApps.getShortcuts(query, userHandle)
                // Check if our shortcut still exists
                if (shortcuts?.any { it.id == shortcutId } == true) {
                    textView.text = appName
                    return true
                }
                textView.text = ""
                return false
            } catch (e: Exception) {
                e.printStackTrace()
                textView.text = ""
                return false
            }
        }

        // Regular app check
        if (isPackageInstalled(requireContext(), packageName, userString)) {
            textView.text = appName
            return true
        }
        textView.text = ""
        return false
    }

    private fun hideHomeApps() {
        homeAppViews.forEach { it.visibility = View.GONE }
    }

    private fun launchAppOrShortcut(
        appName: String,
        packageName: String,
        activityClassName: String?,
        shortcutId: String?,
        isShortcut: Boolean,
        userString: String,
        fallback: (() -> Unit)? = null,
    ) {
        if (appName.isEmpty()) {
            showLongPressToast()
            return
        }
        if (isShortcut && !shortcutId.isNullOrEmpty()) {
            launchShortcut(
                packageName = packageName,
                shortcutId = shortcutId,
                shortcutLabel = appName,
                userString = userString
            )
        } else if (packageName.isNotEmpty()) {
            launchApp(
                appName = appName,
                packageName = packageName,
                activityClassName = activityClassName,
                userString = userString
            )
        } else {
            fallback?.invoke()
        }
    }

    private fun launchShortcut(shortcutId: String, packageName: String, shortcutLabel: String, userString: String) {
        viewModel.selectedApp(
            AppModel.PinnedShortcut(
                shortcutId = shortcutId,
                appLabel = shortcutLabel,
                user = getUserHandleFromString(requireContext(), userString),
                key = null,
                appPackage = packageName,
                isNew = false,
            ),
            Constants.FLAG_LAUNCH_APP
        )
    }

    private fun launchApp(appName: String, packageName: String, activityClassName: String?, userString: String) {
        viewModel.selectedApp(
            AppModel.App(
                appLabel = appName,
                key = null,
                appPackage = packageName,
                activityClassName = activityClassName,
                isNew = false,
                user = getUserHandleFromString(requireContext(), userString)
            ),
            Constants.FLAG_LAUNCH_APP
        )
    }

    private fun homeAppClicked(location: Int) {
        launchAppOrShortcut(
            appName = prefs.getAppName(location),
            packageName = prefs.getAppPackage(location),
            activityClassName = prefs.getAppActivityClassName(location),
            shortcutId = prefs.getShortcutId(location),
            isShortcut = prefs.getIsShortcut(location),
            userString = prefs.getAppUser(location)
        )
    }

    private fun performGesture(gesture: String) {
        when (prefs.getGestureAction(gesture)) {
            Constants.GestureAction.NONE -> {}
            Constants.GestureAction.APP -> launchGestureApp(gesture)
            Constants.GestureAction.APP_DRAWER -> showAppList(Constants.FLAG_LAUNCH_APP)
            Constants.GestureAction.NOTIFICATIONS -> expandNotificationDrawer(requireContext())
            Constants.GestureAction.LOCK -> lockScreen(gesture)
            Constants.GestureAction.SEARCH -> requireContext().openSearch()
            Constants.GestureAction.CALL_LOG -> openCallLog(requireContext())
            Constants.GestureAction.CAMERA -> openCameraApp(requireContext())
            Constants.GestureAction.VIDEO_CAMERA -> openVideoCamera(requireContext())
            Constants.GestureAction.SETTINGS -> try {
                findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun launchGestureApp(gesture: String) {
        val fallback: (() -> Unit)? = when (gesture) {
            Constants.Gesture.LEFT -> ({ openCameraApp(requireContext()) })
            Constants.Gesture.RIGHT -> ({ openDialerApp(requireContext()) })
            else -> null
        }
        val appName = prefs.getGestureAppName(gesture)
        if (appName.isEmpty()) return
        launchAppOrShortcut(
            appName = appName,
            packageName = prefs.getGestureAppPackage(gesture),
            activityClassName = prefs.getGestureAppClassName(gesture),
            shortcutId = prefs.getGestureShortcutId(gesture),
            isShortcut = prefs.getGestureIsShortcut(gesture),
            userString = prefs.getGestureAppUser(gesture),
            fallback = fallback
        )
    }

    private fun lockScreen(gesture: String) {
        if (!prefs.lockModeOn) {
            // Double tap stays silent like the original; other gestures explain what's missing
            if (gesture != Constants.Gesture.DOUBLE_TAP)
                requireContext().showToast(getString(R.string.please_turn_on_double_tap_to_unlock))
            return
        }
        if (Constants.USE_ACCESSIBILITY_LOCK) {
            if (isAccessServiceEnabled(requireContext())) binding.lock.performClick()
            else {
                requireContext().showToast(getString(R.string.please_turn_on_double_tap_to_unlock))
                findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
            }
        } else lockPhone()
    }

    private fun showAppList(flag: Int, rename: Boolean = false, includeHiddenApps: Boolean = false) {
        viewModel.getAppList(includeHiddenApps)
        try {
            findNavController().navigate(
                R.id.action_mainFragment_to_appListFragment,
                bundleOf(
                    Constants.Key.FLAG to flag,
                    Constants.Key.RENAME to rename
                )
            )
        } catch (e: Exception) {
            findNavController().navigate(
                R.id.appListFragment,
                bundleOf(
                    Constants.Key.FLAG to flag,
                    Constants.Key.RENAME to rename
                )
            )
            e.printStackTrace()
        }
    }

    private fun lockPhone() {
        requireActivity().runOnUiThread {
            try {
                deviceManager.lockNow()
            } catch (e: SecurityException) {
                requireContext().showToast(getString(R.string.please_turn_on_double_tap_to_unlock), Toast.LENGTH_LONG)
                findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
            } catch (e: Exception) {
                requireContext().showToast(getString(R.string.launcher_failed_to_lock_device), Toast.LENGTH_LONG)
                prefs.lockModeOn = false
            }
        }
    }

    private fun showStatusBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            requireActivity().window.insetsController?.show(WindowInsets.Type.statusBars())
        else
            @Suppress("DEPRECATION", "InlinedApi")
            requireActivity().window.decorView.apply {
                systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            }
    }

    private fun hideStatusBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            requireActivity().window.insetsController?.hide(WindowInsets.Type.statusBars())
        else {
            @Suppress("DEPRECATION")
            requireActivity().window.decorView.apply {
                systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE or View.SYSTEM_UI_FLAG_FULLSCREEN
            }
        }
    }

    private fun openScreenTimeDigitalWellbeing() {
        if (prefs.screenTimeAppPackage.isNotBlank()) {
            launchApp(
                "Screen Time",
                prefs.screenTimeAppPackage,
                prefs.screenTimeAppClassName,
                prefs.screenTimeAppUser
            )
            return
        }
        val intent = Intent()
        try {
            intent.setClassName(
                Constants.DIGITAL_WELLBEING_PACKAGE_NAME,
                Constants.DIGITAL_WELLBEING_ACTIVITY
            )
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                intent.setClassName(
                    Constants.DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME,
                    Constants.DIGITAL_WELLBEING_SAMSUNG_ACTIVITY
                )
                startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun showLongPressToast() = requireContext().showToast(getString(R.string.long_press_to_select_app))

    private fun textOnClick(view: View) = onClick(view)

    private fun textOnLongClick(view: View) = onLongClick(view)

    private fun getSwipeGestureListener(context: Context): View.OnTouchListener {
        return object : OnSwipeTouchListener(context) {
            override fun onSwipeLeft() = performGesture(Constants.Gesture.LEFT)  // finger moves left
            override fun onSwipeRight() = performGesture(Constants.Gesture.RIGHT)  // finger moves right
            override fun onSwipeUp() = performGesture(Constants.Gesture.UP)
            override fun onSwipeDown() = performGesture(Constants.Gesture.DOWN)

            override fun onLongClick() {
                super.onLongClick()
                try {
                    findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
                    viewModel.firstOpen(false)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            override fun onDoubleClick() = performGesture(Constants.Gesture.DOUBLE_TAP)

            override fun onClick() {
                super.onClick()
                viewModel.checkForMessages.call()
            }
        }
    }

    private fun getViewSwipeTouchListener(context: Context, view: View): View.OnTouchListener {
        return object : ViewSwipeTouchListener(context, view) {
            override fun onSwipeLeft() = performGesture(Constants.Gesture.LEFT)  // finger moves left
            override fun onSwipeRight() = performGesture(Constants.Gesture.RIGHT)  // finger moves right
            override fun onSwipeUp() = performGesture(Constants.Gesture.UP)
            override fun onSwipeDown() = performGesture(Constants.Gesture.DOWN)

            override fun onLongClick(view: View) {
                super.onLongClick(view)
                textOnLongClick(view)
            }

            override fun onClick(view: View) {
                super.onClick(view)
                textOnClick(view)
            }
        }
    }

    /**
     * Home slot touches (named apps and icons): tap and swipes as usual; hold to pick the item up
     * and drag it up or down to reorder. Holding without moving runs [onHoldStill].
     */
    private inner class SlotDragListener(
        context: Context,
        private val view: View,
        private val position: Int,
        private val views: () -> List<View>,
        private val slotOffset: Int,
        private val count: () -> Int,
        private val liftScale: Float,
        private val onHoldStill: () -> Unit,
        private val onMoved: () -> Unit,
    ) : View.OnTouchListener {
        private val swipes = object : ViewSwipeTouchListener(context, view) {
            override fun onSwipeLeft() = performGesture(Constants.Gesture.LEFT)
            override fun onSwipeRight() = performGesture(Constants.Gesture.RIGHT)
            override fun onSwipeUp() = performGesture(Constants.Gesture.UP)
            override fun onSwipeDown() = performGesture(Constants.Gesture.DOWN)
            override fun onClick(view: View) = textOnClick(view)
            override fun onLongClick(view: View) {} // handled below
        }
        private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var dragging = false
        private var target = position
        private val pickUp = Runnable { startDrag() }

        override fun onTouch(v: View, event: android.view.MotionEvent): Boolean {
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    dragging = false
                    view.postDelayed(pickUp, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                }

                android.view.MotionEvent.ACTION_MOVE -> {
                    if (dragging) {
                        drag(event.rawY - downY)
                        return true
                    }
                    if (kotlin.math.abs(event.rawY - downY) > slop || kotlin.math.abs(event.rawX - downX) > slop)
                        view.removeCallbacks(pickUp)
                }

                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    view.removeCallbacks(pickUp)
                    if (dragging) {
                        drop(event.actionMasked == android.view.MotionEvent.ACTION_UP)
                        return true
                    }
                }
            }
            if (!dragging) swipes.onTouch(v, event)
            return true
        }

        private fun startDrag() {
            dragging = true
            target = position
            view.parent?.requestDisallowInterceptTouchEvent(true)
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            // Grow from the side the text or icon sits on, so it doesn't jump sideways
            val endSide = (view as? TextView)?.let { (it.gravity and Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.END || (it.gravity and Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT } ?: false
            view.pivotX = when {
                view !is TextView -> view.width / 2f
                endSide -> view.width.toFloat()
                (view.gravity and Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL -> view.width / 2f
                else -> 0f
            }
            view.pivotY = view.height / 2f
            view.animate().scaleX(liftScale).scaleY(liftScale).setDuration(120).start()
        }

        private fun drag(dy: Float) {
            view.translationY = dy
            val step = view.height.coerceAtLeast(1)
            val newTarget = (position + Math.round(dy / step)).coerceIn(1, count())
            if (newTarget == target) return
            target = newTarget
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            // Open a gap where the item would land
            views().forEachIndexed { i, other ->
                if (other === view) return@forEachIndexed
                val p = i + 1
                val shift = when {
                    target > position && p in (position + 1)..target -> -step
                    target < position && p in target until position -> step
                    else -> 0
                }
                other.animate().translationY(shift.toFloat()).setDuration(150).start()
            }
        }

        private fun drop(released: Boolean) {
            dragging = false
            view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            views().forEach {
                it.animate().cancel()
                it.translationY = 0f
            }
            if (!released) return
            if (target != position) {
                prefs.moveSlot(slotOffset, position, target)
                onMoved()
            } else onHoldStill()
        }
    }

    private fun showIconMenu(position: Int) {
        val slot = Constants.ICON_SLOT_OFFSET + position
        if (prefs.getAppName(slot).isEmpty()) {
            showAppList(Constants.iconAppFlag(position), rename = false, includeHiddenApps = true)
            return
        }
        requireContext().showChoiceDialog(
            R.string.app,
            listOf(getString(R.string.change_app), getString(R.string.remove))
        ) { choice ->
            if (choice == 0) showAppList(Constants.iconAppFlag(position), rename = false, includeHiddenApps = true)
            else {
                prefs.clearHomeApp(slot)
                populateIconApps()
            }
        }
    }

    override fun onDestroyView() {
        breathing?.stop()
        breathing = null
        homeWidgets?.stop()
        homeWidgets = null
        super.onDestroyView()
        _binding = null
    }
}