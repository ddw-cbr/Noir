package app.olauncher.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.location.Geocoder
import android.location.LocationManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import app.olauncher.data.FolderStore
import app.olauncher.helper.FontManager
import app.olauncher.helper.OlDialog
import app.olauncher.helper.WeatherRepository
import app.olauncher.helper.dpToPx
import app.olauncher.helper.showInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.BuildConfig
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogNotWorkingBinding
import app.olauncher.databinding.DialogTextSizeBinding
import app.olauncher.databinding.FragmentSettingsBinding
import app.olauncher.helper.appUsagePermissionGranted
import app.olauncher.helper.createDialog
import app.olauncher.helper.copyToClipboard
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.hideStatusBar
import app.olauncher.helper.isAccessServiceEnabled
import app.olauncher.helper.isDarkThemeOn
import app.olauncher.helper.isEinkDisplay
import app.olauncher.helper.isOlauncherDefault
import app.olauncher.helper.isTablet
import app.olauncher.helper.openAppInfo
import app.olauncher.helper.openUrl
import app.olauncher.helper.setPlainWallpaper
import app.olauncher.helper.showPopupMenu
import app.olauncher.helper.showStatusBar
import app.olauncher.helper.showToast
import app.olauncher.listener.DeviceAdmin

class SettingsFragment : BaseFragment(), View.OnClickListener, View.OnLongClickListener {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var deviceManager: DevicePolicyManager
    private lateinit var componentName: ComponentName

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private var dialog: OlDialog? = null
    private var citySearchJob: Job? = null
    private var cityDialog: OlDialog? = null

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@registerForActivityResult
        val ok = app.olauncher.helper.SettingsBackup.export(requireContext(), uri)
        requireContext().showToast(if (ok) R.string.settings_exported else R.string.settings_export_failed)
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        if (app.olauncher.helper.SettingsBackup.import(requireContext(), uri)) {
            requireContext().showToast(R.string.settings_imported)
            WeatherRepository.clearCache(requireContext())
            viewModel.getAppList()
            viewModel.refreshHome(true)
            viewModel.refreshWidgets()
            requireActivity().recreate()
        } else requireContext().showToast(R.string.settings_import_failed, Toast.LENGTH_LONG)
    }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) useCurrentLocation()
        else requireContext().showToast(R.string.location_permission_denied)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = activity?.run {
            ViewModelProvider(this)[MainViewModel::class.java]
        } ?: throw Exception("Invalid Activity")
        viewModel.isOlauncherDefault()

        deviceManager = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        componentName = ComponentName(requireContext(), DeviceAdmin::class.java)
        checkAdminPermission()

        binding.homeAppsNum.text = prefs.homeAppsNum.toString()
        populateIconColumn()
        populateProMessage()
        populateKeyboardText()
        populateScreenTimeOnOff()
        populateLockSettings()
        // Home button for recents feature disabled
        // populateHomeButtonRecents()
        populateAppThemeText()
        populateTextSize()
        populateBoldFont()
        populateAlignment()
        populateStatusBar()
        populateDateTime()
        populateSwipeApps()
        populateActionHints()
        populateExtras()
        initClickListeners()
        initObservers()
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.olauncherHiddenApps -> showHiddenApps()
            R.id.screenTimeOnOff -> viewModel.showDialog.postValue(Constants.Dialog.DIGITAL_WELLBEING)
            R.id.appInfo -> openAppInfo(requireContext(), Process.myUserHandle(), BuildConfig.APPLICATION_ID)
            R.id.setLauncher -> viewModel.resetLauncherLiveData.call()
            // Home button for recents feature disabled
            // R.id.homeButtonRecents -> toggleHomeButtonRecents()
            R.id.autoShowKeyboard -> toggleKeyboardText()
            R.id.homeAppsNum -> showHomeAppsNumMenu(view)
            R.id.dock -> {
                prefs.dockEnabled = !prefs.dockEnabled
                populateIconColumn()
                viewModel.refreshHome(true)
            }
            R.id.dockAppsNum -> if (!prefs.dockEnabled) requireContext().showToast(R.string.dock_off_hint)
            else view.showPopupMenu(
                configure = { menu -> for (n in 0..Constants.MAX_DOCK_APPS) menu.add(Menu.NONE, n, n, n.toString()) }
            ) { item ->
                prefs.dockAppsNum = item.itemId
                populateIconColumn()
                viewModel.refreshHome(true)
            }
            R.id.iconColumn -> {
                prefs.iconColumnEnabled = !prefs.iconColumnEnabled
                populateIconColumn()
                viewModel.refreshHome(true)
            }
            R.id.iconAppsNum -> if (!prefs.iconColumnEnabled) requireContext().showToast(R.string.icon_column_off_hint)
            else view.showPopupMenu(
                configure = { menu -> for (n in 0..Constants.MAX_ICON_APPS) menu.add(Menu.NONE, n, n, n.toString()) }
            ) { item ->
                prefs.iconAppsNum = item.itemId
                binding.iconAppsNum.text = item.itemId.toString()
                viewModel.refreshHome(true)
            }
            R.id.alignment -> showAlignmentMenu(view)
            R.id.statusBar -> toggleStatusBar()
            R.id.dateTime -> showDateTimeMenu(view)
            R.id.appThemeText -> showAppThemeMenu(view, showSystem = false)
            R.id.textSizeValue -> showTextSizeDialog()
            R.id.boldFont -> toggleBoldFont()
            R.id.fontName -> findNavController().navigate(R.id.action_settingsFragment_to_fontPickerFragment)
            R.id.clockSize -> showClockSizeMenu(view)
            R.id.batteryOnTop -> {
                prefs.batteryOnTop = !prefs.batteryOnTop
                binding.batteryOnTop.text = getString(if (prefs.batteryOnTop) R.string.on else R.string.off)
            }
            R.id.breathe -> {
                prefs.breatheWhenCharging = !prefs.breatheWhenCharging
                binding.breathe.text = getString(if (prefs.breatheWhenCharging) R.string.on else R.string.off)
            }
            R.id.drawerAlphabet -> {
                prefs.drawerAlphabet = !prefs.drawerAlphabet
                binding.drawerAlphabet.text = getString(if (prefs.drawerAlphabet) R.string.on else R.string.off)
        binding.breathe.text = getString(if (prefs.breatheWhenCharging) R.string.on else R.string.off)
            }
            R.id.crashReport -> {
                app.olauncher.helper.CrashLog.read(requireContext())?.let {
                    requireContext().copyToClipboard(it)
                    requireContext().showToast(R.string.crash_copied, Toast.LENGTH_LONG)
                }
            }
            R.id.tasksOnHome -> {
                prefs.tasksOnHome = !prefs.tasksOnHome
                populateTaskAccounts()
                viewModel.refreshWidgets()
            }
            R.id.googleTasksAccount -> toggleTaskAccount(app.olauncher.tasks.TaskProvider.GOOGLE)
            R.id.msTodoAccount -> toggleTaskAccount(app.olauncher.tasks.TaskProvider.MICROSOFT)
            R.id.msClientId -> requireContext().showInputDialog(
                title = R.string.ms_client_id,
                hint = R.string.ms_client_id_hint,
                initial = app.olauncher.tasks.AccountsStore(requireContext()).msClientId,
            ) {
                app.olauncher.tasks.AccountsStore(requireContext()).msClientId = it
                populateTaskAccounts()
            }
            R.id.exportSettings -> exportLauncher.launch("noir-settings.json")
            R.id.importSettings -> importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
            R.id.widgetsCount -> findNavController().navigate(R.id.action_settingsFragment_to_widgetsFragment)
            R.id.foldersCount -> findNavController().navigate(R.id.action_settingsFragment_to_foldersFragment)
            R.id.weatherCity -> showCityDialog()
            R.id.weatherOnHome -> toggleWeatherOnHome()
            R.id.weatherUnits -> toggleWeatherUnits()

            R.id.swipeLeftApp -> showGestureMenu(view, Constants.Gesture.LEFT)
            R.id.swipeRightApp -> showGestureMenu(view, Constants.Gesture.RIGHT)
            R.id.swipeUpApp -> showGestureMenu(view, Constants.Gesture.UP)
            R.id.swipeDownApp -> showGestureMenu(view, Constants.Gesture.DOWN)
            R.id.toggleLock -> showGestureMenu(view, Constants.Gesture.DOUBLE_TAP)


        }
    }

    override fun onLongClick(view: View): Boolean {
        when (view.id) {
            R.id.alignment -> {
                prefs.appLabelAlignment = prefs.homeAlignment
                findNavController().navigate(R.id.action_settingsFragment_to_appListFragment)
                requireContext().showToast(getString(R.string.alignment_changed))
            }

            R.id.appThemeText -> showAppThemeMenu(view, showSystem = true)
            R.id.toggleLock -> if (Constants.USE_ACCESSIBILITY_LOCK) {
                // Turning the service off needs no disclosure, turning it on does
                if (isAccessServiceEnabled(requireContext()))
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                else
                    showAccessibilityDialog()
            }
        }
        return true
    }

    private fun initClickListeners() {
        binding.olauncherHiddenApps.setOnClickListener(this)
        binding.appInfo.setOnClickListener(this)
        binding.setLauncher.setOnClickListener(this)
        binding.autoShowKeyboard.setOnClickListener(this)
        binding.toggleLock.setOnClickListener(this)
        // Home button for recents feature disabled
        // binding.homeButtonRecents.setOnClickListener(this)
        binding.homeAppsNum.setOnClickListener(this)
        binding.iconAppsNum.setOnClickListener(this)
        binding.iconColumn.setOnClickListener(this)
        binding.dock.setOnClickListener(this)
        binding.dockAppsNum.setOnClickListener(this)
        binding.screenTimeOnOff.setOnClickListener(this)
        binding.alignment.setOnClickListener(this)
        binding.statusBar.setOnClickListener(this)
        binding.dateTime.setOnClickListener(this)
        binding.swipeLeftApp.setOnClickListener(this)
        binding.swipeRightApp.setOnClickListener(this)
        binding.appThemeText.setOnClickListener(this)
        binding.textSizeValue.setOnClickListener(this)
        binding.boldFont.setOnClickListener(this)
        binding.fontName.setOnClickListener(this)
        binding.clockSize.setOnClickListener(this)
        binding.batteryOnTop.setOnClickListener(this)
        binding.weatherAttribution.setOnClickListener { requireContext().openUrl("https://open-meteo.com/") }
        binding.drawerAlphabet.setOnClickListener(this)
        binding.breathe.setOnClickListener(this)
        binding.exportSettings.setOnClickListener(this)
        binding.googleTasksAccount.setOnClickListener(this)
        binding.tasksOnHome.setOnClickListener(this)
        binding.msTodoAccount.setOnClickListener(this)
        binding.msClientId.setOnClickListener(this)
        binding.crashReport.setOnClickListener(this)
        binding.crashReport.setOnLongClickListener {
            app.olauncher.helper.CrashLog.clear(requireContext())
            populateCrashReport()
            requireContext().showToast(R.string.crash_cleared)
            true
        }
        binding.importSettings.setOnClickListener(this)
        binding.widgetsCount.setOnClickListener(this)
        binding.foldersCount.setOnClickListener(this)
        binding.weatherCity.setOnClickListener(this)
        binding.weatherOnHome.setOnClickListener(this)
        binding.weatherUnits.setOnClickListener(this)
        binding.swipeUpApp.setOnClickListener(this)
        binding.swipeDownApp.setOnClickListener(this)

        binding.alignment.setOnLongClickListener(this)
        binding.appThemeText.setOnLongClickListener(this)
        binding.toggleLock.setOnLongClickListener(this)
    }

    private fun initObservers() {
        if (prefs.firstSettingsOpen) {
            viewModel.showDialog.postValue(Constants.Dialog.ABOUT)
            prefs.firstSettingsOpen = false
        }
        viewModel.isOlauncherDefault.observe(viewLifecycleOwner) {
            if (it) {
                binding.setLauncher.text = getString(R.string.change_default_launcher)
                prefs.toShowHintCounter += 1
            }
        }
        viewModel.homeAppAlignment.observe(viewLifecycleOwner) {
            populateAlignment()
        }
        viewModel.updateSwipeApps.observe(viewLifecycleOwner) {
            populateSwipeApps()
        }
    }

    // Popup menus

    private fun showHomeAppsNumMenu(anchor: View) {
        anchor.showPopupMenu(
            configure = { menu ->
                for (num in 0..Constants.MAX_HOME_APPS) menu.add(Menu.NONE, num, num, num.toString())
            }
        ) { item -> updateHomeAppsNum(item.itemId) }
    }

    private fun showDateTimeMenu(anchor: View) {
        anchor.showPopupMenu(R.menu.date_time) { item ->
            when (item.itemId) {
                R.id.dateTimeOn -> toggleDateTime(Constants.DateTime.ON)
                R.id.dateTimeOff -> toggleDateTime(Constants.DateTime.OFF)
                R.id.dateOnly -> toggleDateTime(Constants.DateTime.DATE_ONLY)
            }
        }
    }

    private fun showAlignmentMenu(anchor: View) {
        anchor.showPopupMenu(
            R.menu.alignment,
            configure = { menu ->
                menu.findItem(R.id.alignmentBottom).setTitle(
                    if (prefs.homeBottomAlignment) R.string.bottom_on else R.string.bottom_off
                )
            }
        ) { item ->
            when (item.itemId) {
                R.id.alignmentLeft -> viewModel.updateHomeAlignment(Gravity.START)
                R.id.alignmentCenter -> viewModel.updateHomeAlignment(Gravity.CENTER)
                R.id.alignmentRight -> viewModel.updateHomeAlignment(Gravity.END)
                R.id.alignmentBottom -> updateHomeBottomAlignment()
            }
        }
    }

    // "System" stays hidden unless the row is long pressed
    private fun showAppThemeMenu(anchor: View, showSystem: Boolean) {
        anchor.showPopupMenu(
            R.menu.app_theme,
            configure = { menu -> menu.findItem(R.id.themeSystem).isVisible = showSystem }
        ) { item ->
            when (item.itemId) {
                R.id.themeLight -> updateTheme(AppCompatDelegate.MODE_NIGHT_NO)
                R.id.themeDark -> updateTheme(AppCompatDelegate.MODE_NIGHT_YES)
                R.id.themeSystem -> updateTheme(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
        }
    }

    // Dialogs

    private fun showDialog(newDialog: OlDialog) {
        dialog?.dismiss()
        dialog = newDialog
        newDialog.showRespectingStatusBar()
    }

    private fun showTextSizeDialog() {
        var stepper: DialogTextSizeBinding? = null
        val dialog = requireContext().createDialog(R.string.text_size, R.string.okay) { container ->
            DialogTextSizeBinding.inflate(layoutInflater, container, false).also { stepper = it }.root
        }
        stepper?.apply {
            textSizeCurrent.text = formatScale(pendingOrCurrentTextSizeScale())
            textSizeMinus.setOnClickListener { adjustTextSizePreview(-0.1f, this) }
            textSizePlus.setOnClickListener { adjustTextSizePreview(0.1f, this) }
        }
        dialog.setOnDismissListener { applyTextSizeScale() }
        showDialog(dialog)
    }

    // Play policy: prominent disclosure and an explicit Accept before sending the user to
    // accessibility settings. Not now, the close icon, back or tapping outside never count as consent.
    private fun showAccessibilityDialog() {
        showDialog(
            requireContext().createDialog(
                title = R.string.accessibility_permission,
                action = R.string.accept,
                message = R.string.accessibility_disclosure,
                neutral = R.string.not_now,
                onAction = { openAccessibilityService() },
            ) { container ->
                android.widget.Space(container.context)
            }
        )
    }

    private fun toggleStatusBar() {
        prefs.showStatusBar = !prefs.showStatusBar
        populateStatusBar()
    }

    private fun populateStatusBar() {
        if (prefs.showStatusBar) {
            requireActivity().window.showStatusBar()
            binding.statusBar.text = getString(R.string.on)
        } else {
            requireActivity().window.hideStatusBar()
            binding.statusBar.text = getString(R.string.off)
        }
    }

    private fun toggleDateTime(selected: Int) {
        prefs.dateTimeVisibility = selected
        populateDateTime()
        viewModel.toggleDateTime()
    }

    private fun populateDateTime() {
        binding.dateTime.text = getString(
            when (prefs.dateTimeVisibility) {
                Constants.DateTime.DATE_ONLY -> R.string.date
                Constants.DateTime.ON -> R.string.on
                else -> R.string.off
            }
        )
    }

    private fun showHiddenApps() {
        if (prefs.hiddenApps.isEmpty()) {
            requireContext().showToast(getString(R.string.no_hidden_apps))
            return
        }
        viewModel.getHiddenApps()
        findNavController().navigate(
            R.id.action_settingsFragment_to_appListFragment,
            bundleOf(Constants.Key.FLAG to Constants.FLAG_HIDDEN_APPS)
        )
    }

    private fun checkAdminPermission() {
        val isAdmin: Boolean = deviceManager.isAdminActive(componentName)
        if (!Constants.USE_ACCESSIBILITY_LOCK)
            prefs.lockModeOn = isAdmin
    }

    private fun openAccessibilityService() {
        // prefs.lockModeOn = true
        populateLockSettings()
        if (Constants.USE_ACCESSIBILITY_LOCK)
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun toggleLockMode() {
        if (Constants.USE_ACCESSIBILITY_LOCK) {
            if (!prefs.lockModeOn && !isAccessServiceEnabled(requireContext())) {
                showAccessibilityDialog()
                return
            }
            prefs.lockModeOn = !prefs.lockModeOn
        } else {
            val isAdmin: Boolean = deviceManager.isAdminActive(componentName)
            if (isAdmin) {
                removeActiveAdmin("Admin permission removed.")
                prefs.lockModeOn = false
            } else {
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
                intent.putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    getString(R.string.admin_permission_message)
                )
                requireActivity().startActivityForResult(intent, Constants.REQUEST_CODE_ENABLE_ADMIN)
            }
        }
        populateLockSettings()
    }

    private fun removeActiveAdmin(toastMessage: String? = null) {
        try {
            deviceManager.removeActiveAdmin(componentName) // for backward compatibility
            requireContext().showToast(toastMessage)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateHomeAppsNum(num: Int) {
        binding.homeAppsNum.text = num.toString()
        prefs.homeAppsNum = num
        viewModel.refreshHome(true)
    }

    private var pendingTextSizeScale: Float = -1f

    private fun pendingOrCurrentTextSizeScale(): Float =
        if (pendingTextSizeScale > 0) pendingTextSizeScale else prefs.textSizeScale

    private fun formatScale(scale: Float): String = String.format("%.1f", scale)

    private fun adjustTextSizePreview(delta: Float, dialogBinding: DialogTextSizeBinding) {
        val maxScale = if (isTablet(requireContext())) 2.0f else 1.5f
        val current = pendingOrCurrentTextSizeScale()
        val newScale = Math.round((current + delta) * 10f) / 10f
        val clamped = newScale.coerceIn(0.5f, maxScale)
        if (clamped == current) return
        pendingTextSizeScale = clamped
        val formatted = formatScale(clamped)
        binding.textSizeValue.text = formatted
        dialogBinding.textSizeCurrent.text = formatted
    }

    private fun applyTextSizeScale() {
        if (pendingTextSizeScale < 0 || prefs.textSizeScale == pendingTextSizeScale) {
            pendingTextSizeScale = -1f
            return
        }
        prefs.textSizeScale = pendingTextSizeScale
        pendingTextSizeScale = -1f
        val activity = activity ?: return
        if (activity.isChangingConfigurations.not())
            activity.recreate()
    }

    private fun toggleKeyboardText() {
        if (prefs.autoShowKeyboard && prefs.keyboardMessageShown.not()) {
            viewModel.showDialog.postValue(Constants.Dialog.KEYBOARD)
            prefs.keyboardMessageShown = true
        } else {
            prefs.autoShowKeyboard = !prefs.autoShowKeyboard
            populateKeyboardText()
        }
    }

    private fun updateTheme(appTheme: Int) {
        if (AppCompatDelegate.getDefaultNightMode() == appTheme) return
        showThemeWallpaperDialog(appTheme)
    }

    private fun applyTheme(appTheme: Int) {
        prefs.appTheme = appTheme
        populateAppThemeText(appTheme)
        setAppTheme(appTheme)
    }

    // Daily wallpaper off: keep the user's own wallpaper, or switch to a plain one matching the theme.
    // Closing the dialog (X or back) cancels the theme change.
    private fun showThemeWallpaperDialog(appTheme: Int) {
        val dark = when (appTheme) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> Resources.getSystem().configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        val color = if (dark) android.R.color.black else android.R.color.white
        showDialog(
            requireContext().createDialog(
                title = R.string.wallpaper,
                action = if (dark) R.string.black else R.string.white,
                message = R.string.theme_wallpaper_message,
                neutral = R.string.keep_current,
                onNeutral = { applyTheme(appTheme) },
                onAction = {
                    setPlainWallpaper(requireContext(), color)
                    applyTheme(appTheme)
                },
            )
        )
    }

    private fun setAppTheme(theme: Int) {
        if (AppCompatDelegate.getDefaultNightMode() == theme) return
        requireActivity().recreate()
    }

    private fun setPlainWallpaper(appTheme: Int) {
        when (appTheme) {
            AppCompatDelegate.MODE_NIGHT_YES -> setPlainWallpaper(requireContext(), android.R.color.black)
            AppCompatDelegate.MODE_NIGHT_NO -> setPlainWallpaper(requireContext(), android.R.color.white)
            else -> {
                if (requireContext().isDarkThemeOn())
                    setPlainWallpaper(requireContext(), android.R.color.black)
                else setPlainWallpaper(requireContext(), android.R.color.white)
            }
        }
    }

    private fun populateAppThemeText(appTheme: Int = prefs.appTheme) {
        when (appTheme) {
            AppCompatDelegate.MODE_NIGHT_YES -> binding.appThemeText.text = getString(R.string.dark)
            AppCompatDelegate.MODE_NIGHT_NO -> binding.appThemeText.text = getString(R.string.light)
            else -> binding.appThemeText.text = getString(R.string.system_default)
        }
    }

    private fun populateTextSize() {
        binding.textSizeValue.text = formatScale(prefs.textSizeScale)
    }

    private fun toggleBoldFont() {
        prefs.boldFont = !prefs.boldFont
        populateBoldFont()
        requireActivity().recreate()
    }

    private fun populateBoldFont() {
        binding.boldFont.text = getString(if (prefs.boldFont) R.string.on else R.string.off)
    }

    private fun populateScreenTimeOnOff() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (requireContext().appUsagePermissionGranted()) binding.screenTimeOnOff.text = getString(R.string.on)
            else binding.screenTimeOnOff.text = getString(R.string.off)
        } else binding.screenTimeLayout.visibility = View.GONE
    }

    private fun populateKeyboardText() {
        if (prefs.autoShowKeyboard) binding.autoShowKeyboard.text = getString(R.string.on)
        else binding.autoShowKeyboard.text = getString(R.string.off)
    }

    private fun updateHomeBottomAlignment() {
        if (viewModel.isOlauncherDefault.value != true) {
            requireContext().showToast(getString(R.string.please_set_olauncher_as_default_first), Toast.LENGTH_LONG)
            return
        }
        prefs.homeBottomAlignment = !prefs.homeBottomAlignment
        populateAlignment()
        viewModel.updateHomeAlignment(prefs.homeAlignment)
    }

    private fun populateAlignment() {
        when (prefs.homeAlignment) {
            Gravity.START -> binding.alignment.text = getString(R.string.left)
            Gravity.CENTER -> binding.alignment.text = getString(R.string.center)
            Gravity.END -> binding.alignment.text = getString(R.string.right)
        }
    }

    // Home button for recents feature disabled
    // private fun toggleHomeButtonRecents() {
    //     if (!prefs.homeButtonShowRecents && !isAccessServiceEnabled(requireContext())) {
    //         showAccessibilityDialog()
    //         return
    //     }
    //     prefs.homeButtonShowRecents = !prefs.homeButtonShowRecents
    //     populateHomeButtonRecents()
    // }

    // private fun populateHomeButtonRecents() {
    //     binding.homeButtonRecents.text = getString(
    //         if (prefs.homeButtonShowRecents && isAccessServiceEnabled(requireContext())) R.string.on
    //         else R.string.off
    //     )
    // }

    private fun populateLockSettings() = populateSwipeApps()

    private fun populateSwipeApps() {
        binding.swipeLeftApp.text = gestureLabel(Constants.Gesture.LEFT)
        binding.swipeRightApp.text = gestureLabel(Constants.Gesture.RIGHT)
        binding.swipeUpApp.text = gestureLabel(Constants.Gesture.UP)
        binding.swipeDownApp.text = gestureLabel(Constants.Gesture.DOWN)
        binding.toggleLock.text = gestureLabel(Constants.Gesture.DOUBLE_TAP)
    }

    private fun isLockReady(): Boolean = prefs.lockModeOn &&
            (!Constants.USE_ACCESSIBILITY_LOCK || isAccessServiceEnabled(requireContext()))

    private fun gestureLabel(gesture: String): String = when (prefs.getGestureAction(gesture)) {
        Constants.GestureAction.APP -> prefs.getGestureAppName(gesture).ifBlank { getString(R.string.choose_app) }
        Constants.GestureAction.APP_DRAWER -> getString(R.string.action_app_drawer)
        Constants.GestureAction.NOTIFICATIONS -> getString(R.string.action_notifications)
        Constants.GestureAction.LOCK -> if (isLockReady()) getString(R.string.action_lock) else getString(R.string.off)
        Constants.GestureAction.SEARCH -> getString(R.string.action_search)
        Constants.GestureAction.CALL_LOG -> getString(R.string.action_call_log)
        Constants.GestureAction.CAMERA -> getString(R.string.action_camera)
        Constants.GestureAction.VIDEO_CAMERA -> getString(R.string.action_video_camera)
        Constants.GestureAction.SETTINGS -> getString(R.string.action_settings)
        else -> getString(R.string.off)
    }

    private fun showGestureMenu(anchor: View, gesture: String) {
        val actions = listOf(
            Constants.GestureAction.APP to R.string.action_app,
            Constants.GestureAction.APP_DRAWER to R.string.action_app_drawer,
            Constants.GestureAction.CALL_LOG to R.string.action_call_log,
            Constants.GestureAction.CAMERA to R.string.action_camera,
            Constants.GestureAction.VIDEO_CAMERA to R.string.action_video_camera,
            Constants.GestureAction.NOTIFICATIONS to R.string.action_notifications,
            Constants.GestureAction.LOCK to R.string.action_lock,
            Constants.GestureAction.SEARCH to R.string.action_search,
            Constants.GestureAction.SETTINGS to R.string.action_settings,
            Constants.GestureAction.NONE to R.string.action_none,
        )
        anchor.showPopupMenu(
            configure = { menu -> actions.forEachIndexed { i, (id, label) -> menu.add(Menu.NONE, id, i, label) } }
        ) { item ->
            when (item.itemId) {
                Constants.GestureAction.APP -> {
                    viewModel.getAppList(true)
                    findNavController().navigate(
                        R.id.action_settingsFragment_to_appListFragment,
                        bundleOf(Constants.Key.FLAG to gestureFlag(gesture))
                    )
                }

                Constants.GestureAction.LOCK -> {
                    prefs.setGestureAction(gesture, Constants.GestureAction.LOCK)
                    if (!isLockReady()) enableLock()
                }

                else -> prefs.setGestureAction(gesture, item.itemId)
            }
            populateSwipeApps()
        }
    }

    private fun gestureFlag(gesture: String) = when (gesture) {
        Constants.Gesture.LEFT -> Constants.FLAG_SET_SWIPE_LEFT_APP
        Constants.Gesture.RIGHT -> Constants.FLAG_SET_SWIPE_RIGHT_APP
        Constants.Gesture.UP -> Constants.FLAG_SET_SWIPE_UP_APP
        Constants.Gesture.DOWN -> Constants.FLAG_SET_SWIPE_DOWN_APP
        else -> Constants.FLAG_SET_DOUBLE_TAP_APP
    }

    /** Turns on screen locking: accessibility service on Android 9+, device admin before that */
    private fun enableLock() {
        if (Constants.USE_ACCESSIBILITY_LOCK) {
            if (!isAccessServiceEnabled(requireContext())) showAccessibilityDialog()
            else prefs.lockModeOn = true
        } else if (!deviceManager.isAdminActive(componentName)) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
            intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_permission_message))
            requireActivity().startActivityForResult(intent, Constants.REQUEST_CODE_ENABLE_ADMIN)
        } else prefs.lockModeOn = true
    }

    // ---------- Widgets, folders, font, clock, weather ----------

    private fun populateIconColumn() {
        binding.iconColumn.text = getString(if (prefs.iconColumnEnabled) R.string.on else R.string.off)
        binding.iconAppsNum.text = prefs.iconAppsNum.toString()
        binding.iconAppsNum.alpha = if (prefs.iconColumnEnabled) 1f else 0.4f
        binding.dock.text = getString(if (prefs.dockEnabled) R.string.on else R.string.off)
        binding.dockAppsNum.text = prefs.dockAppsNum.toString()
        binding.dockAppsNum.alpha = if (prefs.dockEnabled) 1f else 0.4f
    }

    private fun populateCrashReport() {
        val crash = app.olauncher.helper.CrashLog.read(requireContext())
        binding.crashReport.visibility = if (crash == null) View.GONE else View.VISIBLE
    }

    private fun populateTaskAccounts() {
        val store = app.olauncher.tasks.AccountsStore(requireContext())
        binding.tasksOnHome.text = getString(if (prefs.tasksOnHome) R.string.on else R.string.off)
        binding.googleTasksAccount.text = getString(if (store.googleSignedIn) R.string.tasks_sign_out else R.string.tasks_sign_in)
        binding.msTodoAccount.text = getString(if (store.signedIn(app.olauncher.tasks.TaskProvider.MICROSOFT)) R.string.tasks_sign_out else R.string.tasks_sign_in)
        binding.msClientId.text = store.msClientId.ifBlank { getString(R.string.not_set) }
    }

    private fun toggleTaskAccount(provider: app.olauncher.tasks.TaskProvider) {
        val store = app.olauncher.tasks.AccountsStore(requireContext())
        if (store.signedIn(provider)) {
            store.signOut(provider)
            populateTaskAccounts()
            viewModel.refreshWidgets()
            return
        }
        // Sign-in starts from the widget on the home screen, where its result is shown
        val id = provider.id
        if (id !in HomeWidgets.allMembers(prefs.widgets)) {
            val partner = if (provider == app.olauncher.tasks.TaskProvider.GOOGLE) HomeWidgets.MSTODO else HomeWidgets.GTASKS
            val i = prefs.widgets.indexOf(partner)
            prefs.widgets = if (i >= 0) prefs.widgets.toMutableList().also { it[i] = HomeWidgets.stackOf(listOf(partner, id)) }
            else prefs.widgets + id
            viewModel.refreshWidgets()
        }
        requireContext().showToast(R.string.tasks_sign_in_from_home, Toast.LENGTH_LONG)
        findNavController().popBackStack(R.id.mainFragment, false)
    }

    private fun populateExtras() {
        populateTaskAccounts()
        populateCrashReport()
        binding.widgetsCount.text = prefs.widgets.size.toString()
        binding.foldersCount.text = FolderStore(requireContext()).getAll().size.toString()
        binding.fontName.text = FontManager.fontById(prefs.fontId).label
        binding.clockSize.text = formatScale(prefs.clockSizeScale)
        binding.batteryOnTop.text = getString(if (prefs.batteryOnTop) R.string.on else R.string.off)
        binding.drawerAlphabet.text = getString(if (prefs.drawerAlphabet) R.string.on else R.string.off)
        binding.breathe.text = getString(if (prefs.breatheWhenCharging) R.string.on else R.string.off)
        populateWeatherSettings()
    }

    private fun populateWeatherSettings() {
        binding.weatherCity.text = when {
            !prefs.hasWeatherLocation -> getString(R.string.not_set)
            prefs.weatherCity.isNotBlank() -> prefs.weatherCity
            else -> getString(R.string.current_location)
        }
        binding.weatherOnHome.text = getString(if (prefs.weatherOnHome) R.string.on else R.string.off)
        binding.weatherUnits.text = if (prefs.weatherFahrenheit) "°F" else "°C"
    }

    private fun showClockSizeMenu(anchor: View) {
        val sizes = listOf(0.6f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        anchor.showPopupMenu(
            configure = { menu -> sizes.forEachIndexed { i, size -> menu.add(Menu.NONE, i, i, formatScale(size)) } }
        ) { item ->
            prefs.clockSizeScale = sizes[item.itemId]
            binding.clockSize.text = formatScale(prefs.clockSizeScale)
        }
    }

    private fun toggleWeatherOnHome() {
        if (!prefs.hasWeatherLocation) {
            showCityDialog(enableOnHome = true)
            return
        }
        prefs.weatherOnHome = !prefs.weatherOnHome
        populateWeatherSettings()
        if (prefs.weatherOnHome) viewModel.refreshWeather()
    }

    private fun toggleWeatherUnits() {
        prefs.weatherFahrenheit = !prefs.weatherFahrenheit
        WeatherRepository.clearCache(requireContext())
        populateWeatherSettings()
        viewModel.refreshWeather()
    }

    private fun setWeatherLocation(name: String, latitude: Double, longitude: Double) {
        prefs.weatherCity = name
        prefs.weatherLatitude = latitude.toFloat()
        prefs.weatherLongitude = longitude.toFloat()
        WeatherRepository.clearCache(requireContext())
        populateWeatherSettings()
        viewModel.refreshWeather(force = true)
    }

    private fun showCityDialog(enableOnHome: Boolean = false) {
        cityDialog?.dismiss()
        cityDialog = requireContext().showInputDialog(
            title = R.string.weather_location,
            hint = R.string.city_hint,
            action = R.string.close,
            onTextChanged = { query, options, dialog -> searchCity(query, options, dialog, enableOnHome) },
        ) {}
        // Offer the current location before anything is typed
        cityDialog?.findViewById<LinearLayout>(R.id.options)?.let { options ->
            addOption(options, getString(R.string.use_current_location)) {
                cityDialog?.dismiss()
                if (enableOnHome) prefs.weatherOnHome = true
                locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }

    private fun addOption(options: LinearLayout, label: String, onClick: () -> Unit) {
        options.addView(TextView(requireContext(), null, 0, R.style.TextSmall).apply {
            text = label
            setPadding(0, 10.dpToPx(), 0, 10.dpToPx())
            FontManager.apply(this, prefs)
            setOnClickListener { onClick() }
        })
    }

    private fun searchCity(query: String, options: android.view.ViewGroup, dialog: OlDialog, enableOnHome: Boolean) {
        citySearchJob?.cancel()
        if (query.trim().length < 2) return
        citySearchJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(400)
            val places = WeatherRepository.searchPlaces(query.trim())
            val list = options as? LinearLayout ?: return@launch
            list.removeAllViews()
            if (places.isEmpty()) {
                addOption(list, getString(R.string.no_results)) {}
                return@launch
            }
            places.forEach { place ->
                val label = if (place.detail.isBlank()) place.name else "${place.name}, ${place.detail}"
                addOption(list, label) {
                    dialog.dismiss()
                    if (enableOnHome) prefs.weatherOnHome = true
                    setWeatherLocation(place.name, place.latitude, place.longitude)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun useCurrentLocation() {
        val manager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (location == null) {
            requireContext().showToast(R.string.location_unavailable, Toast.LENGTH_LONG)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val city = withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    Geocoder(requireContext()).getFromLocation(location.latitude, location.longitude, 1)
                        ?.firstOrNull()?.locality
                }.getOrNull()
            }
            setWeatherLocation(city.orEmpty(), location.latitude, location.longitude)
        }
    }

//    private fun populateDigitalWellbeing() {
//        binding.digitalWellbeing.isVisible = requireContext().isPackageInstalled(Constants.DIGITAL_WELLBEING_PACKAGE_NAME).not()
//                && requireContext().isPackageInstalled(Constants.DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME).not()
//                && prefs.hideDigitalWellbeing.not()
//    }

    private fun populateActionHints() {
        if (viewModel.isOlauncherDefault.value != true) return

    }

    private fun populateProMessage() {}

    override fun onDestroyView() {
        // Dismissing the text size dialog applies any pending scale via its dismiss listener
        dialog?.dismiss()
        dialog = null
        cityDialog?.dismiss()
        cityDialog = null
        applyTextSizeScale()
        super.onDestroyView()
        _binding = null
    }

    override fun onDestroy() {
        viewModel.checkForMessages.call()
        super.onDestroy()
    }
}
