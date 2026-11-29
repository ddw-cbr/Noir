package app.olauncher

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.FolderApp
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import app.olauncher.helper.WeatherRepository
import app.olauncher.helper.SingleLiveEvent
import app.olauncher.helper.WallpaperWorker
import app.olauncher.helper.formattedTimeSpent
import app.olauncher.helper.getAppsList
import app.olauncher.helper.getPrivateSpaceApps
import app.olauncher.helper.getPrivateSpaceUserHandle
import app.olauncher.helper.hasBeenMinutes
import app.olauncher.helper.isOlauncherDefault
import app.olauncher.helper.isPackageInstalled
import app.olauncher.helper.isPrivateSpaceLocked
import app.olauncher.helper.showToast
import app.olauncher.helper.usageStats.EventLogWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit


class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext by lazy { application.applicationContext }
    private val prefs = Prefs(appContext)

    val firstOpen = MutableLiveData<Boolean>()
    val refreshHome = MutableLiveData<Boolean>()
    val toggleDateTime = MutableLiveData<Unit>()
    val updateSwipeApps = MutableLiveData<Any>()
    val appList = MutableLiveData<List<AppModel>?>()
    val hiddenApps = MutableLiveData<List<AppModel>?>()
    val isOlauncherDefault = MutableLiveData<Boolean>()
    val launcherResetFailed = MutableLiveData<Boolean>()
    val homeAppAlignment = MutableLiveData<Int>()
    val screenTimeValue = MutableLiveData<String>()
    private var screenTimeJob: Job? = null

    val privateSpaceApps = MutableLiveData<List<AppModel>?>()
    val privateSpaceLocked = MutableLiveData<Boolean>()
    val privateSpaceAvailable = MutableLiveData<Boolean>()

    // Suppress backToHomeScreen during Private Space lock/unlock auth
    var isPrivateSpaceToggling = false

    val weatherUpdated = MutableLiveData<Unit>()
    val refreshWidgets = MutableLiveData<Unit>()
    val openFolder = SingleLiveEvent<String>()
    private var weatherJob: Job? = null

    val showDialog = SingleLiveEvent<String>()
    val checkForMessages = SingleLiveEvent<Unit?>()
    val resetLauncherLiveData = SingleLiveEvent<Unit?>()
    // Home button for recents feature disabled
    // val showRecentApps = SingleLiveEvent<Unit?>()

    fun selectedApp(appModel: AppModel, flag: Int, folderId: String? = null) {
        if (appModel is AppModel.PrivateSpaceHeader) return
        val homePosition = Constants.homeAppPosition(flag)
        if (homePosition > 0) {
            saveHomeApp(appModel, homePosition)
            return
        }
        when (flag) {
            Constants.FLAG_LAUNCH_APP -> {
                when (appModel) {
                    is AppModel.PinnedShortcut -> launchShortcut(appModel)
                    is AppModel.App ->
                        launchApp(appModel.appPackage, appModel.activityClassName, appModel.user)

                    else -> {}
                }
            }

            Constants.FLAG_HIDDEN_APPS -> {
                if (appModel is AppModel.App) {
                    launchApp(appModel.appPackage, appModel.activityClassName, appModel.user)
                }
            }

            Constants.FLAG_SET_SWIPE_LEFT_APP -> saveGestureApp(appModel, Constants.Gesture.LEFT)
            Constants.FLAG_SET_SWIPE_RIGHT_APP -> saveGestureApp(appModel, Constants.Gesture.RIGHT)
            Constants.FLAG_SET_SWIPE_UP_APP -> saveGestureApp(appModel, Constants.Gesture.UP)
            Constants.FLAG_SET_SWIPE_DOWN_APP -> saveGestureApp(appModel, Constants.Gesture.DOWN)
            Constants.FLAG_SET_DOUBLE_TAP_APP -> saveGestureApp(appModel, Constants.Gesture.DOUBLE_TAP)
            Constants.FLAG_SET_WEATHER_APP -> saveWeatherApp(appModel)
            Constants.FLAG_ADD_TO_FOLDER -> addToFolder(appModel, folderId)
            Constants.FLAG_SET_CLOCK_APP -> saveClockApp(appModel)
            Constants.FLAG_SET_CALENDAR_APP -> saveCalendarApp(appModel)
            Constants.FLAG_SET_SCREEN_TIME_APP -> saveScreenTimeApp(appModel)
        }
    }

    private fun launchShortcut(appModel: AppModel.PinnedShortcut) {
        val launcher = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(appModel.appPackage)
            setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        }
        try {
            val shortcut = launcher.getShortcuts(query, appModel.user)
                ?.find { it.id == appModel.shortcutId }
            if (shortcut == null) {
                appContext.showToast(appContext.getString(R.string.shortcut_not_found))
                return
            }
            launcher.startShortcut(shortcut, null, null)
        } catch (_: Exception) {
            appContext.showToast(appContext.getString(R.string.unable_to_open_shortcut))
        }
    }

    private fun saveHomeApp(appModel: AppModel, position: Int) {
        when (appModel) {
            is AppModel.PrivateSpaceHeader -> return
            is AppModel.App -> prefs.setHomeApp(
                position, appModel.appLabel, appModel.appPackage, appModel.user.toString(),
                appModel.activityClassName, isShortcut = false, shortcutId = ""
            )

            is AppModel.PinnedShortcut -> prefs.setHomeApp(
                position, appModel.appLabel, appModel.appPackage, appModel.user.toString(),
                null, isShortcut = true, shortcutId = appModel.shortcutId
            )
        }
        refreshHome(false)
    }

    private fun saveGestureApp(appModel: AppModel, gesture: String) {
        when (appModel) {
            is AppModel.PrivateSpaceHeader -> return
            is AppModel.App -> prefs.setGestureApp(
                gesture, appModel.appLabel, appModel.appPackage, appModel.user.toString(),
                appModel.activityClassName, isShortcut = false, shortcutId = ""
            )

            is AppModel.PinnedShortcut -> prefs.setGestureApp(
                gesture, appModel.appLabel, appModel.appPackage, appModel.user.toString(),
                null, isShortcut = true, shortcutId = appModel.shortcutId
            )
        }
        prefs.setGestureAction(gesture, Constants.GestureAction.APP)
        updateSwipeApps()
    }

    private fun saveWeatherApp(appModel: AppModel) {
        if (appModel is AppModel.App && !FolderStore.isFolder(appModel.appPackage)) {
            prefs.weatherAppPackage = appModel.appPackage
            prefs.weatherAppUser = appModel.user.toString()
            prefs.weatherAppClassName = appModel.activityClassName.orEmpty()
        }
    }

    private fun addToFolder(appModel: AppModel, folderId: String?) {
        if (folderId == null || FolderStore.isFolder(appModel.appPackage) || appModel.appPackage.isEmpty()) return
        val app = when (appModel) {
            is AppModel.App -> FolderApp(
                appModel.appLabel, appModel.appPackage, appModel.activityClassName,
                appModel.user.toString(), false, ""
            )

            is AppModel.PinnedShortcut -> FolderApp(
                appModel.appLabel, appModel.appPackage, null,
                appModel.user.toString(), true, appModel.shortcutId
            )

            else -> return
        }
        FolderStore(appContext).addApp(folderId, app)
    }

    fun refreshWeather(force: Boolean = false) {
        if (!force && weatherJob?.isActive == true) return
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            val result = WeatherRepository.refresh(appContext)
            if (result == null && force) appContext.showToast(appContext.getString(R.string.weather_failed))
            weatherUpdated.value = Unit
        }
    }

    fun refreshWidgets() {
        refreshWidgets.value = Unit
    }

    private fun saveClockApp(appModel: AppModel) {
        if (appModel is AppModel.App && !FolderStore.isFolder(appModel.appPackage)) {
            prefs.clockAppPackage = appModel.appPackage
            prefs.clockAppUser = appModel.user.toString()
            prefs.clockAppClassName = appModel.activityClassName
        }
    }

    private fun saveCalendarApp(appModel: AppModel) {
        if (appModel is AppModel.App && !FolderStore.isFolder(appModel.appPackage)) {
            prefs.calendarAppPackage = appModel.appPackage
            prefs.calendarAppUser = appModel.user.toString()
            prefs.calendarAppClassName = appModel.activityClassName
        }
    }

    private fun saveScreenTimeApp(appModel: AppModel) {
        if (appModel is AppModel.App && !FolderStore.isFolder(appModel.appPackage)) {
            prefs.screenTimeAppPackage = appModel.appPackage
            prefs.screenTimeAppUser = appModel.user.toString()
            prefs.screenTimeAppClassName = appModel.activityClassName
        }
    }

    fun firstOpen(value: Boolean) {
        firstOpen.postValue(value)
    }

    fun refreshHome(appCountUpdated: Boolean) {
        refreshHome.value = appCountUpdated
    }

    fun toggleDateTime() {
        toggleDateTime.postValue(Unit)
    }

    private fun updateSwipeApps() {
        updateSwipeApps.postValue(Unit)
    }

    private fun launchApp(packageName: String, activityClassName: String?, userHandle: UserHandle) {
        if (FolderStore.isFolder(packageName)) {
            openFolder.postValue(FolderStore.folderId(packageName))
            return
        }
        val launcher = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val activityInfo = launcher.getActivityList(packageName, userHandle)

        val isActivityValid = activityClassName.isNullOrBlank().not()
                && activityInfo.any { it.componentName.className == activityClassName }

        val component = if (isActivityValid)
            ComponentName(packageName, activityClassName)
        else {
            when (activityInfo.size) {
                0 -> {
                    appContext.showToast(appContext.getString(R.string.app_not_found))
                    return
                }

                1 -> ComponentName(packageName, activityInfo[0].name)
                else -> ComponentName(packageName, activityInfo[activityInfo.size - 1].name)
            }.also { prefs.updateAppActivityClassName(packageName, it.className) }
        }

        try {
            launcher.startMainActivity(component, userHandle, null, null)
        } catch (e: SecurityException) {
            try {
                launcher.startMainActivity(component, android.os.Process.myUserHandle(), null, null)
            } catch (e: Exception) {
                appContext.showToast(appContext.getString(R.string.unable_to_open_app))
            }
        } catch (e: Exception) {
            appContext.showToast(appContext.getString(R.string.unable_to_open_app))
        }
    }

    fun getAppList(includeHiddenApps: Boolean = false) {
        viewModelScope.launch {
            val apps = getAppsList(appContext, prefs, includeRegularApps = true, includeHiddenApps)
            apps.addAll(folderAppModels(includeHiddenApps))
            apps.sortWith(compareBy(java.text.Collator.getInstance()) { it.appLabel })
            appList.value = apps
        }
        getPrivateSpaceAppList()
    }

    fun getHiddenApps() {
        viewModelScope.launch {
            val apps = getAppsList(appContext, prefs, includeRegularApps = false, includeHiddenApps = true)
            apps.addAll(folderAppModels(includeHidden = true, onlyHidden = true))
            hiddenApps.value = apps
        }
    }

    /** Folders, shown in app lists as pseudo apps */
    private fun folderAppModels(includeHidden: Boolean, onlyHidden: Boolean = false): List<AppModel> {
        val user = android.os.Process.myUserHandle()
        val hidden = prefs.hiddenApps
        return FolderStore(appContext).getAll().mapNotNull { folder ->
            val isHidden = hidden.contains(folder.packageKey + "|" + user.toString())
            if ((isHidden && !includeHidden) || (onlyHidden && !isHidden)) return@mapNotNull null
            AppModel.App(
                appLabel = folder.name,
                key = null,
                appPackage = folder.packageKey,
                activityClassName = null,
                isNew = false,
                user = user,
            )
        }
    }

    fun isOlauncherDefault() {
        isOlauncherDefault.value = isOlauncherDefault(appContext)
    }

    fun setWallpaperWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val uploadWorkRequest = PeriodicWorkRequestBuilder<WallpaperWorker>(4, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(
                Constants.WALLPAPER_WORKER_NAME,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                uploadWorkRequest
            )
    }

    fun cancelWallpaperWorker() {
        WorkManager.getInstance(appContext).cancelUniqueWork(Constants.WALLPAPER_WORKER_NAME)
        prefs.dailyWallpaperUrl = ""
        prefs.dailyWallpaper = false
    }

    fun updateHomeAlignment(gravity: Int) {
        prefs.homeAlignment = gravity
        homeAppAlignment.value = prefs.homeAlignment
    }

    fun getTodaysScreenTime() {
        // Skip the once-a-minute limit when there's nothing to show yet, e.g. after a process restart
        if (screenTimeValue.value != null && prefs.screenTimeLastUpdated.hasBeenMinutes(1).not()) return
        if (screenTimeJob?.isActive == true) return

        screenTimeJob = viewModelScope.launch {
            // Start of today in millis
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startTime = calendar.timeInMillis
            val endTime = System.currentTimeMillis()

            // Querying a whole day of usage events is slow, so keep it off the main thread
            val timeSpent = withContext(Dispatchers.IO) {
                val eventLogWrapper = EventLogWrapper(appContext)
                eventLogWrapper.getTotalForegroundTime(
                    eventLogWrapper.getForegroundStatsByTimestamps(startTime, endTime)
                )
            }
            screenTimeValue.value = appContext.formattedTimeSpent(timeSpent)
            prefs.screenTimeLastUpdated = endTime
        }
    }

    fun getPrivateSpaceAppList() {
        viewModelScope.launch {
            val handle = getPrivateSpaceUserHandle(appContext)
            privateSpaceAvailable.value = handle != null
            if (handle != null) {
                privateSpaceLocked.value = isPrivateSpaceLocked(appContext, handle)
                privateSpaceApps.value = getPrivateSpaceApps(appContext, prefs)
            } else {
                privateSpaceLocked.value = true
                privateSpaceApps.value = emptyList()
            }
        }
    }

    fun openPrivateSpaceSettings() {
        try {
            val intent = Intent("android.settings.PRIVATE_SPACE_SETTINGS")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            } catch (_: Exception) {
                appContext.showToast(appContext.getString(R.string.unable_to_open_app))
            }
        }
    }

    fun togglePrivateSpaceLock() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val handle = getPrivateSpaceUserHandle(appContext) ?: return
        try {
            isPrivateSpaceToggling = true
            val userManager = appContext.getSystemService(Context.USER_SERVICE) as UserManager
            val currentlyLocked = userManager.isQuietModeEnabled(handle)
            userManager.requestQuietModeEnabled(!currentlyLocked, handle)
        } catch (e: Exception) {
            isPrivateSpaceToggling = false
            e.printStackTrace()
        }
    }

    fun setDefaultClockApp() {
        viewModelScope.launch {
            try {
                Constants.CLOCK_APP_PACKAGES.firstOrNull { appContext.isPackageInstalled(it) }?.let { packageName ->
                    appContext.packageManager.getLaunchIntentForPackage(packageName)?.component?.className?.let {
                        prefs.clockAppPackage = packageName
                        prefs.clockAppClassName = it
                        prefs.clockAppUser = android.os.Process.myUserHandle().toString()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
