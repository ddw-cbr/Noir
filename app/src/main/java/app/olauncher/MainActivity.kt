package app.olauncher

import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.core.os.bundleOf
import app.olauncher.ui.HomeWidgets
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.findNavController
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.ActivityMainBinding
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.hasBeenDays
import app.olauncher.helper.hasBeenHours
import app.olauncher.helper.hasBeenMinutes
import app.olauncher.helper.isDarkThemeOn
import app.olauncher.helper.isDaySince
import app.olauncher.helper.isDefaultLauncher
import app.olauncher.helper.OlDialog
import app.olauncher.helper.createDialog
import app.olauncher.helper.isEinkDisplay
import app.olauncher.helper.isOlauncherDefault
import app.olauncher.helper.isSystemAnimationsDisabled
import app.olauncher.helper.isTablet
import app.olauncher.helper.openUrl
import app.olauncher.helper.resetLauncherViaFakeActivity
import app.olauncher.helper.setPlainWallpaper
import app.olauncher.helper.showLauncherSelector
import app.olauncher.helper.showMessageDialog
import app.olauncher.helper.showToast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var navController: NavController
    private lateinit var viewModel: MainViewModel
    private lateinit var binding: ActivityMainBinding
    private var timerJob: Job? = null
    private var isResumed = false
    private var profileReceiver: BroadcastReceiver? = null
    private var launcherAppsCallback: LauncherApps.Callback? = null
    private var messageDialog: OlDialog? = null
    /** The widget being added; kept in prefs so a restart while its setup screen is open doesn't lose it */
    private var pendingWidgetId: Int
        get() = prefs.getInt("PENDING_WIDGET_ID", -1)
        set(value) = prefs.putInt("PENDING_WIDGET_ID", value)

    val appWidgetHost: AppWidgetHost by lazy { app.olauncher.ui.NoirWidgetHost(applicationContext, Constants.APP_WIDGET_HOST_ID) }

//    override fun onBackPressed() {
//        if (navController.currentDestination?.id != R.id.mainFragment)
//            super.onBackPressed()
//    }

    override fun attachBaseContext(context: Context) {
        val newConfig = Configuration(context.resources.configuration)
        newConfig.fontScale = Prefs(context).textSizeScale
        applyOverrideConfiguration(newConfig)
        super.attachBaseContext(context)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        app.olauncher.helper.CrashLog.install(this)
        prefs = Prefs(this)
        prefs.applyGestureDefaultsOnce()
        if (isEinkDisplay()) prefs.appTheme = AppCompatDelegate.MODE_NIGHT_NO
        AppCompatDelegate.setDefaultNightMode(prefs.appTheme)
        super.onCreate(savedInstanceState)
        if (prefs.boldFont) theme.applyStyle(R.style.BoldFontOverlay, true)
        if (isEinkDisplay() || isSystemAnimationsDisabled()) theme.applyStyle(R.style.NoAnimationOverlay, true)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        navController = this.findNavController(R.id.nav_host_fragment)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        val onBackPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Back never leaves the home screen; elsewhere it pops the nav stack
                if (navController.currentDestination?.id != R.id.mainFragment)
                    navController.popBackStack()
            }
        }
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)

        if (prefs.firstOpen) {
            viewModel.firstOpen(true)
            prefs.firstOpen = false
            prefs.firstOpenTime = System.currentTimeMillis()
            viewModel.setDefaultClockApp()
            viewModel.resetLauncherLiveData.call()
        }

        initObservers(viewModel)
        viewModel.getAppList()
        registerShortcutCallback()
        setupOrientation()

        window.addFlags(FLAG_LAYOUT_NO_LIMITS)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            profileReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    viewModel.isPrivateSpaceToggling = false
                    viewModel.getPrivateSpaceAppList()
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            }
            registerReceiver(profileReceiver, filter)
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
        restartLauncherOrCheckTheme()
    }

    override fun onResume() {
        super.onResume()
        isResumed = true
        viewModel.isPrivateSpaceToggling = false
        viewModel.getAppList()
    }

    private fun registerShortcutCallback() {
        val launcherApps = getSystemService(LauncherApps::class.java)
        launcherAppsCallback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: android.os.UserHandle) = Unit
            override fun onPackageAdded(packageName: String, user: android.os.UserHandle) = Unit
            override fun onPackageChanged(packageName: String, user: android.os.UserHandle) = Unit
            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: android.os.UserHandle,
                replacing: Boolean,
            ) = Unit

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: android.os.UserHandle,
                replacing: Boolean,
            ) = Unit

            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: MutableList<ShortcutInfo>,
                user: android.os.UserHandle,
            ) {
                viewModel.getAppList()
            }
        }
        launcherApps.registerCallback(launcherAppsCallback!!)
    }

    override fun onStop() {
        runCatching { appWidgetHost.stopListening() }
        isResumed = false
        backToHomeScreen()
        super.onStop()
    }

    override fun onUserLeaveHint() {
        backToHomeScreen()
        super.onUserLeaveHint()
    }

    override fun onNewIntent(intent: Intent?) {
        // Home button for recents feature disabled
        // val alreadyHome = navController.currentDestination?.id == R.id.mainFragment
        backToHomeScreen()
        // if (alreadyHome && isResumed && prefs.homeButtonShowRecents)
        //     viewModel.showRecentApps.call()
        super.onNewIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppCompatDelegate.setDefaultNightMode(prefs.appTheme)
    }

    private fun initObservers(viewModel: MainViewModel) {
        viewModel.launcherResetFailed.observe(this) {
            openLauncherChooser(it)
        }
        viewModel.resetLauncherLiveData.observe(this) {
            when {
                // Before Android 10 there's no home role, only the old trick of toggling a second home screen
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> resetLauncherViaFakeActivity()
                // Already the home app: open the system page to change it. Toggling the fake
                // home activity here would wipe the default and make Android ask again later.
                isDefaultLauncher() -> try {
                    startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                else -> showLauncherSelector(Constants.REQUEST_CODE_LAUNCHER_SELECTOR)
            }
        }
        viewModel.checkForMessages.observe(this) {
            checkForMessages()
        }
        viewModel.openFolder.observe(this) { folderId ->
            try {
                navController.navigate(R.id.folderFragment, bundleOf(Constants.Key.FOLDER_ID to folderId))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        viewModel.showDialog.observe(this) {
            when (it) {
                Constants.Dialog.ABOUT -> {
                    showMessage(R.string.app_name, R.string.welcome_to_olauncher_settings, R.string.okay) {}
                }

                Constants.Dialog.HIDDEN -> {
                    showMessage(R.string.hidden_apps, R.string.hidden_apps_message, R.string.okay) {
                    }
                }

                Constants.Dialog.KEYBOARD -> {
                    showMessage(R.string.app_name, R.string.keyboard_message, R.string.okay) {
                    }
                }

                Constants.Dialog.DIGITAL_WELLBEING -> {
                    showMessage(R.string.screen_time, R.string.app_usage_message, R.string.permission) {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                }

                Constants.Dialog.PRO_MESSAGE -> {}
            }
        }
    }

    private fun showMessage(title: Int, message: Int, action: Int, clickListener: () -> Unit) {
        messageDialog?.dismiss()
        messageDialog = showMessageDialog(title, message, action, clickListener)
    }

    private fun checkForMessages() {
        if (prefs.firstOpenTime == 0L)
            prefs.firstOpenTime = System.currentTimeMillis()

        val calendar = Calendar.getInstance()
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        if (dayOfYear == 1 && dayOfYear != prefs.shownOnDayOfYear) {
            prefs.shownOnDayOfYear = dayOfYear
            showMessage(R.string.hey, R.string.new_year_wish, R.string.cheers) {}
            return
        } else if (dayOfYear == 32 && dayOfYear != prefs.shownOnDayOfYear) {
            prefs.shownOnDayOfYear = dayOfYear
            showMessage(R.string.hey, R.string.new_year_wish_1, R.string.cheers) {}
            return
        }

        when (prefs.userState) {

            else -> {}
        }
    }

    @SuppressLint("SourceLockedOrientationActivity")
    private fun setupOrientation() {
        if (isTablet(this) || Build.VERSION.SDK_INT == Build.VERSION_CODES.O)
            return
        // In Android 8.0, windowIsTranslucent cannot be used with screenOrientation=portrait
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun backToHomeScreen() {
        if (viewModel.isPrivateSpaceToggling) return
        messageDialog?.dismiss()
        if (navController.currentDestination?.id != R.id.mainFragment)
            navController.popBackStack(R.id.mainFragment, false)
    }

    private fun setPlainWallpaper() {
        if (this.isDarkThemeOn())
            setPlainWallpaper(this, android.R.color.black)
        else setPlainWallpaper(this, android.R.color.white)
    }

    private fun openLauncherChooser(resetFailed: Boolean) {
        if (resetFailed) {
            val intent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            startActivity(intent)
        }
    }

    private fun restartLauncherOrCheckTheme(forceRestart: Boolean = false) {
        // Never restart while a widget's setup screen is open: its answer would get lost
        if (pendingWidgetId != -1 && !forceRestart) return checkTheme()
        if (forceRestart || prefs.launcherRestartTimestamp.hasBeenHours(4)) {
            prefs.launcherRestartTimestamp = System.currentTimeMillis()
            cacheDir.deleteRecursively()
            recreate()
        } else
            checkTheme()
    }

    private fun checkTheme() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            delay(200)
            val themeMismatch =
                (prefs.appTheme == AppCompatDelegate.MODE_NIGHT_YES && getColorFromAttr(R.attr.primaryColor) != getColor(R.color.white))
                        || (prefs.appTheme == AppCompatDelegate.MODE_NIGHT_NO && getColorFromAttr(R.attr.primaryColor) != getColor(R.color.black))
            // If recreating doesn't fix the theme (e.g. an OEM ROM overriding it), don't recreate in an endless loop (#734)
            if (themeMismatch && prefs.launcherRestartTimestamp.hasBeenMinutes(1))
                restartLauncherOrCheckTheme(true)
        }
    }

    override fun onDestroy() {
        messageDialog?.dismiss()
        messageDialog = null
        launcherAppsCallback?.let {
            getSystemService(LauncherApps::class.java).unregisterCallback(it)
        }
        profileReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }

    /** Sign-in problems in a dialog that stays until read, with the reason and Google's code */
    fun showSignInError(reason: String) {
        messageDialog?.dismiss()
        messageDialog = createDialog(R.string.tasks_sign_in_failed, R.string.okay) { container ->
            android.widget.TextView(container.context, null, 0, R.style.TextSmall).apply {
                text = reason
                setTextIsSelectable(true)
                setPadding(0, 16, 0, 8)
            }
        }.also { it.showRespectingStatusBar() }
    }

    // ---------- Android widgets ----------

    fun addSystemWidget(info: AppWidgetProviderInfo) {
        val id = try {
            appWidgetHost.allocateAppWidgetId()
        } catch (e: Exception) {
            showWidgetProblem(getString(R.string.widget_error_allocate))
            return
        }
        pendingWidgetId = id
        val manager = AppWidgetManager.getInstance(this)
        val bound = try {
            manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
        } catch (e: Exception) {
            false
        }
        if (bound) configureWidget(id)
        else try {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, Constants.REQUEST_CODE_BIND_WIDGET)
        } catch (e: Exception) {
            cancelWidget(id, getString(R.string.widget_error_bind))
        }
    }

    private fun configureWidget(id: Int) {
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        val optional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                (info?.widgetFeatures ?: 0) and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info?.configure != null && !optional) {
            try {
                appWidgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, Constants.REQUEST_CODE_CONFIGURE_WIDGET, null)
                return
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        finishAddingWidget(id)
    }

    private fun finishAddingWidget(id: Int, configured: Boolean = true) {
        pendingWidgetId = -1
        prefs.widgets = prefs.widgets + "${HomeWidgets.SYSTEM_PREFIX}$id"
        viewModel.refreshWidgets()
        if (configured) showToast(getString(R.string.widget_added))
        else showWidgetProblem(getString(R.string.widget_added_not_configured))
        if (navController.currentDestination?.id == R.id.widgetPickerFragment)
            navController.popBackStack()
    }

    private fun cancelWidget(id: Int, reason: String) {
        pendingWidgetId = -1
        runCatching { appWidgetHost.deleteAppWidgetId(id) }
        showWidgetProblem(reason)
    }

    private fun showWidgetProblem(reason: String) {
        messageDialog?.dismiss()
        messageDialog = createDialog(R.string.widget, R.string.okay) { container ->
            android.widget.TextView(container.context, null, 0, R.style.TextSmall).apply {
                text = reason
                setPadding(0, 16, 0, 8)
            }
        }.also { it.showRespectingStatusBar() }
    }

    /** Opens the widget's own setup screen again (e.g. to pick another list) */
    fun reconfigureWidget(appWidgetId: Int) {
        try {
            appWidgetHost.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0, Constants.REQUEST_CODE_RECONFIGURE_WIDGET, null)
        } catch (e: Exception) {
            showWidgetProblem(getString(R.string.widget_error_configure_open))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val widgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId) ?: pendingWidgetId
        when (requestCode) {
            Constants.REQUEST_CODE_GOOGLE_TASKS -> {
                val error = app.olauncher.tasks.GoogleAuth.handleResult(this, data)
                if (error == null) {
                    app.olauncher.tasks.AccountsStore(this).googleSignedIn = true
                    showToast(getString(R.string.tasks_signed_in))
                    viewModel.refreshWidgets() // rebuilds the widgets and refreshes the lists
                } else showSignInError(error)
            }

            Constants.REQUEST_CODE_BIND_WIDGET -> {
                if (widgetId == -1) return
                if (resultCode == Activity.RESULT_OK) configureWidget(widgetId)
                else cancelWidget(widgetId, getString(R.string.widget_error_bind))
            }

            Constants.REQUEST_CODE_CONFIGURE_WIDGET -> {
                if (widgetId == -1) return
                when {
                    resultCode == Activity.RESULT_OK -> finishAddingWidget(widgetId)
                    // Some apps' setup screens report "cancelled" even after a choice; the widget
                    // is bound, so keep it rather than throw it away
                    AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId) != null ->
                        finishAddingWidget(widgetId, configured = false)

                    else -> cancelWidget(widgetId, getString(R.string.widget_error_configure))
                }
            }

            Constants.REQUEST_CODE_RECONFIGURE_WIDGET -> viewModel.refreshWidgets()

            Constants.REQUEST_CODE_ENABLE_ADMIN -> {
                if (resultCode == Activity.RESULT_OK)
                    prefs.lockModeOn = true
            }

            Constants.REQUEST_CODE_LAUNCHER_SELECTOR -> {
                // The system already made Noir the home app. Running the old reset trick here
                // used to undo that choice, so Android kept asking which launcher to use.
                if (resultCode == Activity.RESULT_OK) viewModel.isOlauncherDefault()
            }
        }
    }
}
