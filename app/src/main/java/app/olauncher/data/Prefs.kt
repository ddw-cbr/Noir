package app.olauncher.data

import android.content.Context
import android.content.SharedPreferences
import android.view.Gravity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

class Prefs(context: Context) {
    private val PREFS_FILENAME = "app.olauncher"

    private val FIRST_OPEN = "FIRST_OPEN"
    private val FIRST_OPEN_TIME = "FIRST_OPEN_TIME"
    private val FIRST_SETTINGS_OPEN = "FIRST_SETTINGS_OPEN"
    private val FIRST_HIDE = "FIRST_HIDE"
    private val USER_STATE = "USER_STATE"
    private val LOCK_MODE = "LOCK_MODE"
    private val HOME_APPS_NUM = "HOME_APPS_NUM"
    private val AUTO_SHOW_KEYBOARD = "AUTO_SHOW_KEYBOARD"
    private val KEYBOARD_MESSAGE = "KEYBOARD_MESSAGE"
    private val DAILY_WALLPAPER = "DAILY_WALLPAPER"
    private val DAILY_WALLPAPER_URL = "DAILY_WALLPAPER_URL"
    private val HOME_ALIGNMENT = "HOME_ALIGNMENT"
    private val HOME_BOTTOM_ALIGNMENT = "HOME_BOTTOM_ALIGNMENT"
    private val APP_LABEL_ALIGNMENT = "APP_LABEL_ALIGNMENT"
    private val STATUS_BAR = "STATUS_BAR"
    private val DATE_TIME_VISIBILITY = "DATE_TIME_VISIBILITY"
    private val SWIPE_LEFT_ENABLED = "SWIPE_LEFT_ENABLED"
    private val SWIPE_RIGHT_ENABLED = "SWIPE_RIGHT_ENABLED"
    private val HIDDEN_APPS = "HIDDEN_APPS"
    private val HIDDEN_APPS_UPDATED = "HIDDEN_APPS_UPDATED"
    private val SHOW_HINT_COUNTER = "SHOW_HINT_COUNTER"
    private val APP_THEME = "APP_THEME"
    private val ABOUT_CLICKED = "ABOUT_CLICKED"
    private val RATE_CLICKED = "RATE_CLICKED"
    private val WALLPAPER_MSG_SHOWN = "WALLPAPER_MSG_SHOWN"
    private val SHARE_SHOWN_TIME = "SHARE_SHOWN_TIME"
    private val TEXT_SIZE_SCALE = "TEXT_SIZE_SCALE"
    private val BOLD_FONT = "BOLD_FONT"
    private val PRO_MESSAGE_SHOWN = "PRO_MESSAGE_SHOWN"
    private val HIDE_SET_DEFAULT_LAUNCHER = "HIDE_SET_DEFAULT_LAUNCHER"
    private val SCREEN_TIME_LAST_UPDATED = "SCREEN_TIME_LAST_UPDATED"
    private val LAUNCHER_RESTART_TIMESTAMP = "LAUNCHER_RECREATE_TIMESTAMP"
    private val SHOWN_ON_DAY_OF_YEAR = "SHOWN_ON_DAY_OF_YEAR"
    // Home button for recents feature disabled
    // private val HOME_BUTTON_SHOW_RECENTS = "HOME_BUTTON_SHOW_RECENTS"

    private val APP_NAME_1 = "APP_NAME_1"
    private val APP_NAME_2 = "APP_NAME_2"
    private val APP_NAME_3 = "APP_NAME_3"
    private val APP_NAME_4 = "APP_NAME_4"
    private val APP_NAME_5 = "APP_NAME_5"
    private val APP_NAME_6 = "APP_NAME_6"
    private val APP_NAME_7 = "APP_NAME_7"
    private val APP_NAME_8 = "APP_NAME_8"
    private val APP_PACKAGE_1 = "APP_PACKAGE_1"
    private val APP_PACKAGE_2 = "APP_PACKAGE_2"
    private val APP_PACKAGE_3 = "APP_PACKAGE_3"
    private val APP_PACKAGE_4 = "APP_PACKAGE_4"
    private val APP_PACKAGE_5 = "APP_PACKAGE_5"
    private val APP_PACKAGE_6 = "APP_PACKAGE_6"
    private val APP_PACKAGE_7 = "APP_PACKAGE_7"
    private val APP_PACKAGE_8 = "APP_PACKAGE_8"
    private val APP_ACTIVITY_CLASS_NAME_1 = "APP_ACTIVITY_CLASS_NAME_1"
    private val APP_ACTIVITY_CLASS_NAME_2 = "APP_ACTIVITY_CLASS_NAME_2"
    private val APP_ACTIVITY_CLASS_NAME_3 = "APP_ACTIVITY_CLASS_NAME_3"
    private val APP_ACTIVITY_CLASS_NAME_4 = "APP_ACTIVITY_CLASS_NAME_4"
    private val APP_ACTIVITY_CLASS_NAME_5 = "APP_ACTIVITY_CLASS_NAME_5"
    private val APP_ACTIVITY_CLASS_NAME_6 = "APP_ACTIVITY_CLASS_NAME_6"
    private val APP_ACTIVITY_CLASS_NAME_7 = "APP_ACTIVITY_CLASS_NAME_7"
    private val APP_ACTIVITY_CLASS_NAME_8 = "APP_ACTIVITY_CLASS_NAME_8"
    private val APP_USER_1 = "APP_USER_1"
    private val APP_USER_2 = "APP_USER_2"
    private val APP_USER_3 = "APP_USER_3"
    private val APP_USER_4 = "APP_USER_4"
    private val APP_USER_5 = "APP_USER_5"
    private val APP_USER_6 = "APP_USER_6"
    private val APP_USER_7 = "APP_USER_7"
    private val APP_USER_8 = "APP_USER_8"

    private val APP_NAME_SWIPE_LEFT = "APP_NAME_SWIPE_LEFT"
    private val APP_NAME_SWIPE_RIGHT = "APP_NAME_SWIPE_RIGHT"
    private val APP_PACKAGE_SWIPE_LEFT = "APP_PACKAGE_SWIPE_LEFT"
    private val APP_PACKAGE_SWIPE_RIGHT = "APP_PACKAGE_SWIPE_RIGHT"
    private val APP_ACTIVITY_CLASS_NAME_SWIPE_LEFT = "APP_ACTIVITY_CLASS_NAME_SWIPE_LEFT"
    private val APP_ACTIVITY_CLASS_NAME_SWIPE_RIGHT = "APP_ACTIVITY_CLASS_NAME_SWIPE_RIGHT"
    private val APP_USER_SWIPE_LEFT = "APP_USER_SWIPE_LEFT"
    private val APP_USER_SWIPE_RIGHT = "APP_USER_SWIPE_RIGHT"
    private val CLOCK_APP_PACKAGE = "CLOCK_APP_PACKAGE"
    private val CLOCK_APP_USER = "CLOCK_APP_USER"
    private val CLOCK_APP_CLASS_NAME = "CLOCK_APP_CLASS_NAME"
    private val CALENDAR_APP_PACKAGE = "CALENDAR_APP_PACKAGE"
    private val CALENDAR_APP_USER = "CALENDAR_APP_USER"
    private val CALENDAR_APP_CLASS_NAME = "CALENDAR_APP_CLASS_NAME"
    private val SCREEN_TIME_APP_PACKAGE = "SCREEN_TIME_APP_PACKAGE"
    private val SCREEN_TIME_APP_USER = "SCREEN_TIME_APP_USER"
    private val SCREEN_TIME_APP_CLASS_NAME = "SCREEN_TIME_APP_CLASS_NAME"

    private val IS_SHORTCUT_1 = "IS_SHORTCUT_1"
    private val SHORTCUT_ID_1 = "SHORTCUT_ID_1"
    private val IS_SHORTCUT_2 = "IS_SHORTCUT_2"
    private val SHORTCUT_ID_2 = "SHORTCUT_ID_2"
    private val IS_SHORTCUT_3 = "IS_SHORTCUT_3"
    private val SHORTCUT_ID_3 = "SHORTCUT_ID_3"
    private val IS_SHORTCUT_4 = "IS_SHORTCUT_4"
    private val SHORTCUT_ID_4 = "SHORTCUT_ID_4"
    private val IS_SHORTCUT_5 = "IS_SHORTCUT_5"
    private val SHORTCUT_ID_5 = "SHORTCUT_ID_5"
    private val IS_SHORTCUT_6 = "IS_SHORTCUT_6"
    private val SHORTCUT_ID_6 = "SHORTCUT_ID_6"
    private val IS_SHORTCUT_7 = "IS_SHORTCUT_7"
    private val SHORTCUT_ID_7 = "SHORTCUT_ID_7"
    private val IS_SHORTCUT_8 = "IS_SHORTCUT_8"
    private val SHORTCUT_ID_8 = "SHORTCUT_ID_8"

    private val SHORTCUT_ID_SWIPE_LEFT = "SHORTCUT_ID_SWIPE_LEFT"
    private val IS_SHORTCUT_SWIPE_LEFT = "IS_SHORTCUT_SWIPE_LEFT"
    private val SHORTCUT_ID_SWIPE_RIGHT = "SHORTCUT_ID_SWIPE_RIGHT"
    private val IS_SHORTCUT_SWIPE_RIGHT = "IS_SHORTCUT_SWIPE_RIGHT"

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_FILENAME, 0)

    var firstOpen: Boolean
        get() = prefs.getBoolean(FIRST_OPEN, true)
        set(value) = prefs.edit { putBoolean(FIRST_OPEN, value).apply() }

    var firstOpenTime: Long
        get() = prefs.getLong(FIRST_OPEN_TIME, 0L)
        set(value) = prefs.edit { putLong(FIRST_OPEN_TIME, value).apply() }

    var firstSettingsOpen: Boolean
        get() = prefs.getBoolean(FIRST_SETTINGS_OPEN, true)
        set(value) = prefs.edit { putBoolean(FIRST_SETTINGS_OPEN, value).apply() }

    var firstHide: Boolean
        get() = prefs.getBoolean(FIRST_HIDE, true)
        set(value) = prefs.edit { putBoolean(FIRST_HIDE, value).apply() }

    var userState: String
        get() = prefs.getString(USER_STATE, Constants.UserState.START).toString()
        set(value) = prefs.edit { putString(USER_STATE, value).apply() }

    var lockModeOn: Boolean
        get() = prefs.getBoolean(LOCK_MODE, false)
        set(value) = prefs.edit { putBoolean(LOCK_MODE, value).apply() }

    var autoShowKeyboard: Boolean
        get() = prefs.getBoolean(AUTO_SHOW_KEYBOARD, true)
        set(value) = prefs.edit { putBoolean(AUTO_SHOW_KEYBOARD, value).apply() }

    var keyboardMessageShown: Boolean
        get() = prefs.getBoolean(KEYBOARD_MESSAGE, false)
        set(value) = prefs.edit { putBoolean(KEYBOARD_MESSAGE, value).apply() }

    var homeAppsNum: Int
        get() = prefs.getInt(HOME_APPS_NUM, 4)
        set(value) = prefs.edit { putInt(HOME_APPS_NUM, value).apply() }

    var homeAlignment: Int
        get() = prefs.getInt(HOME_ALIGNMENT, Gravity.START)
        set(value) = prefs.edit { putInt(HOME_ALIGNMENT, value).apply() }

    var homeBottomAlignment: Boolean
        get() = prefs.getBoolean(HOME_BOTTOM_ALIGNMENT, false)
        set(value) = prefs.edit { putBoolean(HOME_BOTTOM_ALIGNMENT, value).apply() }

    var appLabelAlignment: Int
        get() = prefs.getInt(APP_LABEL_ALIGNMENT, Gravity.START)
        set(value) = prefs.edit { putInt(APP_LABEL_ALIGNMENT, value).apply() }

    var showStatusBar: Boolean
        get() = prefs.getBoolean(STATUS_BAR, false)
        set(value) = prefs.edit { putBoolean(STATUS_BAR, value).apply() }

    var dateTimeVisibility: Int
        get() = prefs.getInt(DATE_TIME_VISIBILITY, Constants.DateTime.ON)
        set(value) = prefs.edit { putInt(DATE_TIME_VISIBILITY, value).apply() }

    var swipeLeftEnabled: Boolean
        get() = prefs.getBoolean(SWIPE_LEFT_ENABLED, true)
        set(value) = prefs.edit { putBoolean(SWIPE_LEFT_ENABLED, value).apply() }

    var swipeRightEnabled: Boolean
        get() = prefs.getBoolean(SWIPE_RIGHT_ENABLED, true)
        set(value) = prefs.edit { putBoolean(SWIPE_RIGHT_ENABLED, value).apply() }

    var appTheme: Int
        get() = prefs.getInt(APP_THEME, AppCompatDelegate.MODE_NIGHT_YES)
        set(value) = prefs.edit { putInt(APP_THEME, value).apply() }

    var textSizeScale: Float
        get() = prefs.getFloat(TEXT_SIZE_SCALE, 1.0f)
        set(value) = prefs.edit { putFloat(TEXT_SIZE_SCALE, value).apply() }

    var boldFont: Boolean
        get() = prefs.getBoolean(BOLD_FONT, false)
        set(value) = prefs.edit { putBoolean(BOLD_FONT, value).apply() }

    var proMessageShown: Boolean
        get() = prefs.getBoolean(PRO_MESSAGE_SHOWN, false)
        set(value) = prefs.edit { putBoolean(PRO_MESSAGE_SHOWN, value).apply() }

    var hideSetDefaultLauncher: Boolean
        get() = prefs.getBoolean(HIDE_SET_DEFAULT_LAUNCHER, false)
        set(value) = prefs.edit { putBoolean(HIDE_SET_DEFAULT_LAUNCHER, value).apply() }

    var screenTimeLastUpdated: Long
        get() = prefs.getLong(SCREEN_TIME_LAST_UPDATED, 0L)
        set(value) = prefs.edit { putLong(SCREEN_TIME_LAST_UPDATED, value).apply() }

    var launcherRestartTimestamp: Long
        get() = prefs.getLong(LAUNCHER_RESTART_TIMESTAMP, 0L)
        set(value) = prefs.edit { putLong(LAUNCHER_RESTART_TIMESTAMP, value).apply() }

    var shownOnDayOfYear: Int
        get() = prefs.getInt(SHOWN_ON_DAY_OF_YEAR, 0)
        set(value) = prefs.edit { putInt(SHOWN_ON_DAY_OF_YEAR, value).apply() }

    // Home button for recents feature disabled
    // var homeButtonShowRecents: Boolean
    //     get() = prefs.getBoolean(HOME_BUTTON_SHOW_RECENTS, false)
    //     set(value) = prefs.edit { putBoolean(HOME_BUTTON_SHOW_RECENTS, value).apply() }

    var hiddenApps: MutableSet<String>
        get() = prefs.getStringSet(HIDDEN_APPS, mutableSetOf()) as MutableSet<String>
        set(value) = prefs.edit { putStringSet(HIDDEN_APPS, value).apply() }

    var hiddenAppsUpdated: Boolean
        get() = prefs.getBoolean(HIDDEN_APPS_UPDATED, false)
        set(value) = prefs.edit { putBoolean(HIDDEN_APPS_UPDATED, value).apply() }

    var toShowHintCounter: Int
        get() = prefs.getInt(SHOW_HINT_COUNTER, 1)
        set(value) = prefs.edit { putInt(SHOW_HINT_COUNTER, value).apply() }

    var aboutClicked: Boolean
        get() = prefs.getBoolean(ABOUT_CLICKED, false)
        set(value) = prefs.edit { putBoolean(ABOUT_CLICKED, value).apply() }

    var rateClicked: Boolean
        get() = prefs.getBoolean(RATE_CLICKED, false)
        set(value) = prefs.edit { putBoolean(RATE_CLICKED, value).apply() }

    var shareShownTime: Long
        get() = prefs.getLong(SHARE_SHOWN_TIME, 0L)
        set(value) = prefs.edit { putLong(SHARE_SHOWN_TIME, value).apply() }

    var appName1: String
        get() = prefs.getString(APP_NAME_1, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_1, value).apply() }

    var appName2: String
        get() = prefs.getString(APP_NAME_2, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_2, value).apply() }

    var appName3: String
        get() = prefs.getString(APP_NAME_3, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_3, value).apply() }

    var appName4: String
        get() = prefs.getString(APP_NAME_4, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_4, value).apply() }

    var appName5: String
        get() = prefs.getString(APP_NAME_5, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_5, value).apply() }

    var appName6: String
        get() = prefs.getString(APP_NAME_6, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_6, value).apply() }

    var appName7: String
        get() = prefs.getString(APP_NAME_7, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_7, value).apply() }

    var appName8: String
        get() = prefs.getString(APP_NAME_8, "").toString()
        set(value) = prefs.edit { putString(APP_NAME_8, value).apply() }

    var appPackage1: String
        get() = prefs.getString(APP_PACKAGE_1, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_1, value).apply() }

    var appPackage2: String
        get() = prefs.getString(APP_PACKAGE_2, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_2, value).apply() }

    var appPackage3: String
        get() = prefs.getString(APP_PACKAGE_3, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_3, value).apply() }

    var appPackage4: String
        get() = prefs.getString(APP_PACKAGE_4, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_4, value).apply() }

    var appPackage5: String
        get() = prefs.getString(APP_PACKAGE_5, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_5, value).apply() }

    var appPackage6: String
        get() = prefs.getString(APP_PACKAGE_6, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_6, value).apply() }

    var appPackage7: String
        get() = prefs.getString(APP_PACKAGE_7, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_7, value).apply() }

    var appPackage8: String
        get() = prefs.getString(APP_PACKAGE_8, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_8, value).apply() }

    var appActivityClassName1: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_1, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_1, value).apply() }

    var appActivityClassName2: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_2, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_2, value).apply() }

    var appActivityClassName3: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_3, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_3, value).apply() }

    var appActivityClassName4: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_4, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_4, value).apply() }

    var appActivityClassName5: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_5, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_5, value).apply() }

    var appActivityClassName6: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_6, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_6, value).apply() }

    var appActivityClassName7: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_7, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_7, value).apply() }

    var appActivityClassName8: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_8, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_8, value).apply() }

    var appUser1: String
        get() = prefs.getString(APP_USER_1, "").toString()
        set(value) = prefs.edit { putString(APP_USER_1, value).apply() }

    var appUser2: String
        get() = prefs.getString(APP_USER_2, "").toString()
        set(value) = prefs.edit { putString(APP_USER_2, value).apply() }

    var appUser3: String
        get() = prefs.getString(APP_USER_3, "").toString()
        set(value) = prefs.edit { putString(APP_USER_3, value).apply() }

    var appUser4: String
        get() = prefs.getString(APP_USER_4, "").toString()
        set(value) = prefs.edit { putString(APP_USER_4, value).apply() }

    var appUser5: String
        get() = prefs.getString(APP_USER_5, "").toString()
        set(value) = prefs.edit { putString(APP_USER_5, value).apply() }

    var appUser6: String
        get() = prefs.getString(APP_USER_6, "").toString()
        set(value) = prefs.edit { putString(APP_USER_6, value).apply() }

    var appUser7: String
        get() = prefs.getString(APP_USER_7, "").toString()
        set(value) = prefs.edit { putString(APP_USER_7, value).apply() }

    var appUser8: String
        get() = prefs.getString(APP_USER_8, "").toString()
        set(value) = prefs.edit { putString(APP_USER_8, value).apply() }

    var appNameSwipeLeft: String
        get() = prefs.getString(APP_NAME_SWIPE_LEFT, "Camera").toString()
        set(value) = prefs.edit { putString(APP_NAME_SWIPE_LEFT, value).apply() }

    var appNameSwipeRight: String
        get() = prefs.getString(APP_NAME_SWIPE_RIGHT, "Phone").toString()
        set(value) = prefs.edit { putString(APP_NAME_SWIPE_RIGHT, value).apply() }

    var appPackageSwipeLeft: String
        get() = prefs.getString(APP_PACKAGE_SWIPE_LEFT, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_SWIPE_LEFT, value).apply() }

    var appActivityClassNameSwipeLeft: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_SWIPE_LEFT, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_SWIPE_LEFT, value).apply() }

    var appPackageSwipeRight: String
        get() = prefs.getString(APP_PACKAGE_SWIPE_RIGHT, "").toString()
        set(value) = prefs.edit { putString(APP_PACKAGE_SWIPE_RIGHT, value).apply() }

    var appActivityClassNameRight: String?
        get() = prefs.getString(APP_ACTIVITY_CLASS_NAME_SWIPE_RIGHT, "").toString()
        set(value) = prefs.edit { putString(APP_ACTIVITY_CLASS_NAME_SWIPE_RIGHT, value).apply() }

    var appUserSwipeLeft: String
        get() = prefs.getString(APP_USER_SWIPE_LEFT, "").toString()
        set(value) = prefs.edit { putString(APP_USER_SWIPE_LEFT, value).apply() }

    var appUserSwipeRight: String
        get() = prefs.getString(APP_USER_SWIPE_RIGHT, "").toString()
        set(value) = prefs.edit { putString(APP_USER_SWIPE_RIGHT, value).apply() }

    var clockAppPackage: String
        get() = prefs.getString(CLOCK_APP_PACKAGE, "").toString()
        set(value) = prefs.edit { putString(CLOCK_APP_PACKAGE, value).apply() }

    var clockAppUser: String
        get() = prefs.getString(CLOCK_APP_USER, "").toString()
        set(value) = prefs.edit { putString(CLOCK_APP_USER, value).apply() }

    var clockAppClassName: String?
        get() = prefs.getString(CLOCK_APP_CLASS_NAME, "").toString()
        set(value) = prefs.edit { putString(CLOCK_APP_CLASS_NAME, value).apply() }

    var calendarAppPackage: String
        get() = prefs.getString(CALENDAR_APP_PACKAGE, "").toString()
        set(value) = prefs.edit { putString(CALENDAR_APP_PACKAGE, value).apply() }

    var calendarAppUser: String
        get() = prefs.getString(CALENDAR_APP_USER, "").toString()
        set(value) = prefs.edit { putString(CALENDAR_APP_USER, value).apply() }

    var calendarAppClassName: String?
        get() = prefs.getString(CALENDAR_APP_CLASS_NAME, "").toString()
        set(value) = prefs.edit { putString(CALENDAR_APP_CLASS_NAME, value).apply() }

    var screenTimeAppPackage: String
        get() = prefs.getString(SCREEN_TIME_APP_PACKAGE, "").toString()
        set(value) = prefs.edit { putString(SCREEN_TIME_APP_PACKAGE, value).apply() }

    var screenTimeAppUser: String
        get() = prefs.getString(SCREEN_TIME_APP_USER, "").toString()
        set(value) = prefs.edit { putString(SCREEN_TIME_APP_USER, value).apply() }

    var screenTimeAppClassName: String?
        get() = prefs.getString(SCREEN_TIME_APP_CLASS_NAME, "").toString()
        set(value) = prefs.edit { putString(SCREEN_TIME_APP_CLASS_NAME, value).apply() }

    var isShortcut1: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_1, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_1, value) }

    var shortcutId1: String
        get() = prefs.getString(SHORTCUT_ID_1, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_1, value) }

    var isShortcut2: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_2, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_2, value) }

    var shortcutId2: String
        get() = prefs.getString(SHORTCUT_ID_2, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_2, value) }

    var isShortcut3: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_3, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_3, value) }

    var shortcutId3: String
        get() = prefs.getString(SHORTCUT_ID_3, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_3, value) }

    var isShortcut4: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_4, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_4, value) }

    var shortcutId4: String
        get() = prefs.getString(SHORTCUT_ID_4, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_4, value) }

    var isShortcut5: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_5, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_5, value) }

    var shortcutId5: String
        get() = prefs.getString(SHORTCUT_ID_5, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_5, value) }

    var isShortcut6: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_6, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_6, value) }

    var shortcutId6: String
        get() = prefs.getString(SHORTCUT_ID_6, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_6, value) }

    var isShortcut7: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_7, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_7, value) }

    var shortcutId7: String
        get() = prefs.getString(SHORTCUT_ID_7, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_7, value) }

    var isShortcut8: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_8, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_8, value) }

    var shortcutId8: String
        get() = prefs.getString(SHORTCUT_ID_8, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_8, value) }

    var shortcutIdSwipeLeft: String
        get() = prefs.getString(SHORTCUT_ID_SWIPE_LEFT, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_SWIPE_LEFT, value) }

    var isShortcutSwipeLeft: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_SWIPE_LEFT, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_SWIPE_LEFT, value) }

    var shortcutIdSwipeRight: String
        get() = prefs.getString(SHORTCUT_ID_SWIPE_RIGHT, "").toString()
        set(value) = prefs.edit { putString(SHORTCUT_ID_SWIPE_RIGHT, value) }

    var isShortcutSwipeRight: Boolean
        get() = prefs.getBoolean(IS_SHORTCUT_SWIPE_RIGHT, false)
        set(value) = prefs.edit { putBoolean(IS_SHORTCUT_SWIPE_RIGHT, value) }

    // Home app slots, keyed as APP_NAME_<n> etc. Slots 1..8 match the original Olauncher keys.
    fun getAppName(location: Int): String = prefs.getString("APP_NAME_$location", "").toString()
    fun getAppPackage(location: Int): String = prefs.getString("APP_PACKAGE_$location", "").toString()
    fun getAppActivityClassName(location: Int): String = prefs.getString("APP_ACTIVITY_CLASS_NAME_$location", "").toString()
    fun getAppUser(location: Int): String = prefs.getString("APP_USER_$location", "").toString()
    fun getShortcutId(location: Int): String = prefs.getString("SHORTCUT_ID_$location", "").toString()
    fun getIsShortcut(location: Int): Boolean = prefs.getBoolean("IS_SHORTCUT_$location", false)

    fun setAppName(location: Int, name: String) = prefs.edit { putString("APP_NAME_$location", name) }
    fun setAppActivityClassName(location: Int, activityClassName: String?) =
        prefs.edit { putString("APP_ACTIVITY_CLASS_NAME_$location", activityClassName) }

    fun setHomeApp(
        location: Int,
        name: String,
        packageName: String,
        user: String,
        activityClassName: String?,
        isShortcut: Boolean,
        shortcutId: String,
    ) = prefs.edit {
        putString("APP_NAME_$location", name)
        putString("APP_PACKAGE_$location", packageName)
        putString("APP_USER_$location", user)
        putString("APP_ACTIVITY_CLASS_NAME_$location", activityClassName)
        putBoolean("IS_SHORTCUT_$location", isShortcut)
        putString("SHORTCUT_ID_$location", shortcutId)
    }

    /** Moves the app in slot [offset]+[from] to [offset]+[to], shifting the ones in between (positions are 1-based) */
    fun moveSlot(offset: Int, from: Int, to: Int) {
        if (from == to) return
        val range = if (from < to) from..to else to..from
        val slots = range.map { i ->
            val p = offset + i
            listOf(getAppName(p), getAppPackage(p), getAppUser(p), getAppActivityClassName(p), getIsShortcut(p).toString(), getShortcutId(p))
        }.toMutableList()
        val moved = slots.removeAt(from - range.first)
        slots.add(to - range.first, moved)
        range.forEachIndexed { i, position ->
            val d = slots[i]
            setHomeApp(offset + position, d[0], d[1], d[2], d[3], d[4].toBoolean(), d[5])
        }
    }

    fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    fun putInt(key: String, value: Int) = prefs.edit { putInt(key, value) }

    fun clearHomeApp(location: Int) = prefs.edit {
        putString("APP_NAME_$location", "")
        putString("APP_PACKAGE_$location", "")
    }

    fun updateAppActivityClassName(packageName: String, activityClassName: String) {
        for (i in 1..Constants.MAX_HOME_APPS) {
            if (getAppPackage(i) == packageName) setAppActivityClassName(i, activityClassName)
        }
        if (clockAppPackage == packageName) clockAppClassName = activityClassName
        if (calendarAppPackage == packageName) calendarAppClassName = activityClassName
        if (screenTimeAppPackage == packageName) screenTimeAppClassName = activityClassName
        if (appPackageSwipeLeft == packageName) appActivityClassNameSwipeLeft = activityClassName
        if (appPackageSwipeRight == packageName) appActivityClassNameRight = activityClassName
    }

    fun getAppRenameLabel(appPackage: String): String = prefs.getString(appPackage, "").toString()

    fun setAppRenameLabel(appPackage: String, renameLabel: String) = prefs.edit { putString(appPackage, renameLabel) }

    // ---------- Gestures ----------
    // Swipe left/right keep using the original Olauncher keys for their app.
    private fun gestureAppKey(gesture: String, field: String): String = when (gesture) {
        Constants.Gesture.LEFT -> when (field) {
            "NAME" -> APP_NAME_SWIPE_LEFT; "PACKAGE" -> APP_PACKAGE_SWIPE_LEFT
            "CLASS" -> APP_ACTIVITY_CLASS_NAME_SWIPE_LEFT; "USER" -> APP_USER_SWIPE_LEFT
            "IS_SHORTCUT" -> IS_SHORTCUT_SWIPE_LEFT; else -> SHORTCUT_ID_SWIPE_LEFT
        }

        Constants.Gesture.RIGHT -> when (field) {
            "NAME" -> APP_NAME_SWIPE_RIGHT; "PACKAGE" -> APP_PACKAGE_SWIPE_RIGHT
            "CLASS" -> APP_ACTIVITY_CLASS_NAME_SWIPE_RIGHT; "USER" -> APP_USER_SWIPE_RIGHT
            "IS_SHORTCUT" -> IS_SHORTCUT_SWIPE_RIGHT; else -> SHORTCUT_ID_SWIPE_RIGHT
        }

        else -> "GESTURE_APP_${field}_$gesture"
    }

    /** Version 2.7: swipe left = recent calls, swipe right = video camera (as requested), applied once */
    fun applyGestureDefaultsOnce() {
        if (prefs.getBoolean("GESTURE_DEFAULTS_27", false)) return
        setGestureAction(Constants.Gesture.LEFT, Constants.GestureAction.CALL_LOG)
        setGestureAction(Constants.Gesture.RIGHT, Constants.GestureAction.VIDEO_CAMERA)
        prefs.edit { putBoolean("GESTURE_DEFAULTS_27", true) }
    }

    fun getGestureAction(gesture: String): Int {
        val default = when (gesture) {
            // Swipe left opens recent calls, unless an app was picked for it before
            Constants.Gesture.LEFT -> when {
                !swipeLeftEnabled -> Constants.GestureAction.NONE
                appPackageSwipeLeft.isBlank() -> Constants.GestureAction.CALL_LOG
                else -> Constants.GestureAction.APP
            }
            Constants.Gesture.RIGHT -> if (swipeRightEnabled) Constants.GestureAction.APP else Constants.GestureAction.NONE
            Constants.Gesture.UP -> Constants.GestureAction.APP_DRAWER
            Constants.Gesture.DOWN -> Constants.GestureAction.NOTIFICATIONS
            else -> Constants.GestureAction.LOCK
        }
        return prefs.getInt("GESTURE_ACTION_$gesture", default)
    }

    fun setGestureAction(gesture: String, action: Int) {
        prefs.edit { putInt("GESTURE_ACTION_$gesture", action) }
        if (gesture == Constants.Gesture.LEFT) swipeLeftEnabled = action != Constants.GestureAction.NONE
        if (gesture == Constants.Gesture.RIGHT) swipeRightEnabled = action != Constants.GestureAction.NONE
    }

    fun getGestureAppName(gesture: String): String = prefs.getString(gestureAppKey(gesture, "NAME"), when (gesture) {
        Constants.Gesture.LEFT -> "Camera"
        Constants.Gesture.RIGHT -> "Phone"
        else -> ""
    }).toString()

    fun getGestureAppPackage(gesture: String): String = prefs.getString(gestureAppKey(gesture, "PACKAGE"), "").toString()
    fun getGestureAppClassName(gesture: String): String = prefs.getString(gestureAppKey(gesture, "CLASS"), "").toString()
    fun getGestureAppUser(gesture: String): String = prefs.getString(gestureAppKey(gesture, "USER"), "").toString()
    fun getGestureIsShortcut(gesture: String): Boolean = prefs.getBoolean(gestureAppKey(gesture, "IS_SHORTCUT"), false)
    fun getGestureShortcutId(gesture: String): String = prefs.getString(gestureAppKey(gesture, "SHORTCUT_ID"), "").toString()

    fun setGestureApp(
        gesture: String,
        name: String,
        packageName: String,
        user: String,
        activityClassName: String?,
        isShortcut: Boolean,
        shortcutId: String,
    ) = prefs.edit {
        putString(gestureAppKey(gesture, "NAME"), name)
        putString(gestureAppKey(gesture, "PACKAGE"), packageName)
        putString(gestureAppKey(gesture, "USER"), user)
        putString(gestureAppKey(gesture, "CLASS"), activityClassName)
        putBoolean(gestureAppKey(gesture, "IS_SHORTCUT"), isShortcut)
        putString(gestureAppKey(gesture, "SHORTCUT_ID"), shortcutId)
    }

    /** Hides the icon column without forgetting its apps */
    /** "arcticons" (built-in Arcticons first), "noir" (Noir's line icons first), "app" (the apps' own monochrome icons first) or an icon pack's package */
    var iconSource: String
        get() = prefs.getString("ICON_SOURCE", "arcticons") ?: "arcticons"
        set(value) = prefs.edit { putString("ICON_SOURCE", value) }

    /** Icon chosen for one app: "noir:<name>", "app", "pack" or "letter"; null = automatic */
    fun getIconOverride(packageName: String): String? = prefs.getString("ICON_OVERRIDE_$packageName", null)
    fun setIconOverride(packageName: String, value: String?) =
        prefs.edit { if (value == null) remove("ICON_OVERRIDE_$packageName") else putString("ICON_OVERRIDE_$packageName", value) }

    var iconColumnEnabled: Boolean
        get() = prefs.getBoolean("ICON_COLUMN_ENABLED", true)
        set(value) = prefs.edit { putBoolean("ICON_COLUMN_ENABLED", value) }

    var dockEnabled: Boolean
        get() = prefs.getBoolean("DOCK_ENABLED", true)
        set(value) = prefs.edit { putBoolean("DOCK_ENABLED", value) }

    var dockAppsNum: Int
        get() = prefs.getInt("DOCK_APPS_NUM", 0)
        set(value) = prefs.edit { putInt("DOCK_APPS_NUM", value) }

    var iconAppsNum: Int
        get() = prefs.getInt("ICON_APPS_NUM", 0)
        set(value) = prefs.edit { putInt("ICON_APPS_NUM", value) }

    var drawerAlphabet: Boolean
        get() = prefs.getBoolean("DRAWER_ALPHABET", true)
        set(value) = prefs.edit { putBoolean("DRAWER_ALPHABET", value) }

    var breatheWhenCharging: Boolean
        get() = prefs.getBoolean("BREATHE_WHEN_CHARGING", true)
        set(value) = prefs.edit { putBoolean("BREATHE_WHEN_CHARGING", value) }

    var batteryOnTop: Boolean
        get() = prefs.getBoolean("BATTERY_ON_TOP", true)
        set(value) = prefs.edit { putBoolean("BATTERY_ON_TOP", value) }

    // ---------- Font ----------
    var fontId: String
        get() = prefs.getString("FONT_ID", "system").toString()
        set(value) = prefs.edit { putString("FONT_ID", value) }

    var clockSizeScale: Float
        get() = prefs.getFloat("CLOCK_SIZE_SCALE", 1.0f)
        set(value) = prefs.edit { putFloat("CLOCK_SIZE_SCALE", value) }

    // ---------- Weather ----------
    var weatherOnHome: Boolean
        get() = prefs.getBoolean("WEATHER_ON_HOME", false)
        set(value) = prefs.edit { putBoolean("WEATHER_ON_HOME", value) }

    var weatherCity: String
        get() = prefs.getString("WEATHER_CITY", "").toString()
        set(value) = prefs.edit { putString("WEATHER_CITY", value) }

    var weatherLatitude: Float
        get() = prefs.getFloat("WEATHER_LAT", Float.NaN)
        set(value) = prefs.edit { putFloat("WEATHER_LAT", value) }

    var weatherLongitude: Float
        get() = prefs.getFloat("WEATHER_LON", Float.NaN)
        set(value) = prefs.edit { putFloat("WEATHER_LON", value) }

    var weatherFahrenheit: Boolean
        get() = prefs.getBoolean("WEATHER_FAHRENHEIT", false)
        set(value) = prefs.edit { putBoolean("WEATHER_FAHRENHEIT", value) }

    var weatherCache: String
        get() = prefs.getString("WEATHER_CACHE", "").toString()
        set(value) = prefs.edit { putString("WEATHER_CACHE", value) }

    var weatherCacheTime: Long
        get() = prefs.getLong("WEATHER_CACHE_TIME", 0L)
        set(value) = prefs.edit { putLong("WEATHER_CACHE_TIME", value) }

    var weatherAppPackage: String
        get() = prefs.getString("WEATHER_APP_PACKAGE", "").toString()
        set(value) = prefs.edit { putString("WEATHER_APP_PACKAGE", value) }

    var weatherAppClassName: String
        get() = prefs.getString("WEATHER_APP_CLASS_NAME", "").toString()
        set(value) = prefs.edit { putString("WEATHER_APP_CLASS_NAME", value) }

    var weatherAppUser: String
        get() = prefs.getString("WEATHER_APP_USER", "").toString()
        set(value) = prefs.edit { putString("WEATHER_APP_USER", value) }

    val hasWeatherLocation: Boolean
        get() = !weatherLatitude.isNaN() && !weatherLongitude.isNaN()

    // ---------- Widgets ----------
    /** Ordered widget ids, e.g. "weather,alarm,sys:12" */
    var widgets: List<String>
        get() = prefs.getString("WIDGETS", "").toString().split(",").filter { it.isNotBlank() }
        set(value) = prefs.edit { putString("WIDGETS", value.joinToString(",")) }

    var widgetPosition: Int
        get() = prefs.getInt("WIDGET_POSITION", Constants.WidgetPosition.ABOVE_APPS)
        set(value) = prefs.edit { putInt("WIDGET_POSITION", value) }

    var noteText: String
        get() = prefs.getString("NOTE_TEXT", "").toString()
        set(value) = prefs.edit { putString("NOTE_TEXT", value) }

    /** Opacity in percent for any home screen widget, by its id */
    fun getWidgetOpacity(id: String): Int = prefs.getInt("WIDGET_OPACITY_$id", 100)
    fun setWidgetOpacity(id: String, value: Int) = prefs.edit { putInt("WIDGET_OPACITY_$id", value) }

    /** How visible another app's widget background is, 0..100 % (100 = as the app draws it) */
    fun getWidgetBackground(id: String): Int = prefs.getInt("WIDGET_BACKGROUND_$id", -1)
    fun setWidgetBackground(id: String, value: Int) = prefs.edit { putInt("WIDGET_BACKGROUND_$id", value) }

    fun getSystemWidgetHeightDp(appWidgetId: Int, default: Int): Int = prefs.getInt("SYS_WIDGET_HEIGHT_$appWidgetId", default)
    fun setSystemWidgetHeightDp(appWidgetId: Int, value: Int) = prefs.edit { putInt("SYS_WIDGET_HEIGHT_$appWidgetId", value) }
    fun getSystemWidgetStyle(appWidgetId: Int): Int =
        prefs.getInt("SYS_WIDGET_STYLE_$appWidgetId", Constants.SystemWidgetStyle.MONOCHROME)

    fun setSystemWidgetStyle(appWidgetId: Int, value: Int) = prefs.edit { putInt("SYS_WIDGET_STYLE_$appWidgetId", value) }

    // ---------- Folders ----------
    /** JSON array of folders, see FolderStore */
    var foldersJson: String
        get() = prefs.getString("FOLDERS_JSON", "[]").toString()
        set(value) = prefs.edit { putString("FOLDERS_JSON", value) }
}
