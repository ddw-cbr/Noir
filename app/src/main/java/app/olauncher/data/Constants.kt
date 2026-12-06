package app.olauncher.data

object Constants {

    /** Screen lock through the accessibility service (Android 9+, full edition) instead of device admin */
    val USE_ACCESSIBILITY_LOCK: Boolean
        get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && !app.olauncher.BuildConfig.LITE


    object Key {
        const val FLAG = "flag"
        const val RENAME = "rename"
        const val FOLDER_ID = "folder_id"
    }

    object Dialog {
        const val ABOUT = "ABOUT"
        const val WALLPAPER = "WALLPAPER"
        const val REVIEW = "REVIEW"
        const val RATE = "RATE"
        const val SHARE = "SHARE"
        const val HIDDEN = "HIDDEN"
        const val KEYBOARD = "KEYBOARD"
        const val DIGITAL_WELLBEING = "DIGITAL_WELLBEING"
        const val PRO_MESSAGE = "PRO_MESSAGE"
    }

    object UserState {
        const val START = "START"
        const val WALLPAPER = "WALLPAPER"
        const val REVIEW = "REVIEW"
        const val RATE = "RATE"
        const val SHARE = "SHARE"
    }

    object DateTime {
        const val OFF = 0
        const val ON = 1
        const val DATE_ONLY = 2

        fun isTimeVisible(dateTimeVisibility: Int): Boolean {
            return dateTimeVisibility == ON
        }

        fun isDateVisible(dateTimeVisibility: Int): Boolean {
            return dateTimeVisibility == ON || dateTimeVisibility == DATE_ONLY
        }
    }

    object CharacterIndicator {
        const val SHOW = 102
        const val HIDE = 101
    }

    val CLOCK_APP_PACKAGES = arrayOf(
        "com.google.android.deskclock", //Google Clock
        "com.sec.android.app.clockpackage", //Samsung Clock
        "com.oneplus.deskclock", //OnePlus Clock
        "com.miui.clock", //Xiaomi Clock
    )

    const val WALL_TYPE_LIGHT = "light"
    const val WALL_TYPE_DARK = "dark"

//    const val THEME_MODE_DARK = 0
//    const val THEME_MODE_LIGHT = 1
//    const val THEME_MODE_SYSTEM = 2

    const val FLAG_LAUNCH_APP = 100
    const val FLAG_HIDDEN_APPS = 101

    // Home app slots use flags 201..(200 + MAX_HOME_APPS)
    const val MAX_HOME_APPS = 15
    private const val FLAG_SET_HOME_APP_BASE = 200
    fun homeAppFlag(position: Int) = FLAG_SET_HOME_APP_BASE + position
    // Icon-only apps: stored like home apps in slots ICON_SLOT_OFFSET + 1.., picked with flags 401..
    const val MAX_ICON_APPS = 8
    const val ICON_SLOT_OFFSET = 100
    private const val FLAG_SET_ICON_APP_BASE = 400
    fun iconAppFlag(position: Int) = FLAG_SET_ICON_APP_BASE + position
    fun iconAppPosition(flag: Int) =
        if (flag in (FLAG_SET_ICON_APP_BASE + 1)..(FLAG_SET_ICON_APP_BASE + MAX_ICON_APPS)) flag - FLAG_SET_ICON_APP_BASE else -1

    // Bottom dock: up to 2 rows of 5 small icons, slots DOCK_SLOT_OFFSET + 1.., flags 501..
    const val MAX_DOCK_APPS = 10
    const val DOCK_COLUMNS = 5
    const val DOCK_SLOT_OFFSET = 150
    private const val FLAG_SET_DOCK_APP_BASE = 500
    fun dockAppFlag(position: Int) = FLAG_SET_DOCK_APP_BASE + position
    fun dockAppPosition(flag: Int) =
        if (flag in (FLAG_SET_DOCK_APP_BASE + 1)..(FLAG_SET_DOCK_APP_BASE + MAX_DOCK_APPS)) flag - FLAG_SET_DOCK_APP_BASE else -1

    fun homeAppPosition(flag: Int) =
        if (flag in (FLAG_SET_HOME_APP_BASE + 1)..(FLAG_SET_HOME_APP_BASE + MAX_HOME_APPS)) flag - FLAG_SET_HOME_APP_BASE else -1

    const val FLAG_SET_SWIPE_LEFT_APP = 11
    const val FLAG_SET_SWIPE_RIGHT_APP = 12
    const val FLAG_SET_CLOCK_APP = 13
    const val FLAG_SET_CALENDAR_APP = 14
    const val FLAG_SET_SCREEN_TIME_APP = 15
    const val FLAG_SET_SWIPE_UP_APP = 16
    const val FLAG_SET_SWIPE_DOWN_APP = 17
    const val FLAG_SET_DOUBLE_TAP_APP = 18
    const val FLAG_ADD_TO_FOLDER = 19
    const val FLAG_SET_WEATHER_APP = 20

    const val REQUEST_CODE_BIND_WIDGET = 701
    const val REQUEST_CODE_CONFIGURE_WIDGET = 702
    const val REQUEST_CODE_GOOGLE_TASKS = 703
    const val REQUEST_CODE_RECONFIGURE_WIDGET = 704

    const val FOLDER_PACKAGE_PREFIX = "noir.folder:"
    const val APP_WIDGET_HOST_ID = 7301

    object Gesture {
        const val LEFT = "LEFT"
        const val RIGHT = "RIGHT"
        const val UP = "UP"
        const val DOWN = "DOWN"
        const val DOUBLE_TAP = "DOUBLE_TAP"
    }

    object GestureAction {
        const val NONE = 0
        const val APP = 1
        const val APP_DRAWER = 2
        const val NOTIFICATIONS = 3
        const val LOCK = 4
        const val SETTINGS = 5
        const val SEARCH = 6
        const val CALL_LOG = 7
        const val CAMERA = 8
        const val VIDEO_CAMERA = 9
    }

    object WidgetPosition {
        const val ABOVE_APPS = 0
        const val BELOW_APPS = 1
    }

    object SystemWidgetStyle {
        const val ORIGINAL = 0
        const val MONOCHROME = 1
        const val MONOCHROME_INVERTED = 2
        /** Only the background goes; text, icons and colours stay as they are */
        const val TRANSPARENT = 3
        /** Earlier "light widget" transparency; now treated the same as [TRANSPARENT] */
        const val TRANSPARENT_INVERTED = 4
    }

    const val REQUEST_CODE_ENABLE_ADMIN = 666
    const val REQUEST_CODE_LAUNCHER_SELECTOR = 678

    const val HINT_RATE_US = 15

    const val LONG_PRESS_DELAY_MS = 500L
    const val ONE_DAY_IN_MILLIS = 86400000L
    const val ONE_HOUR_IN_MILLIS = 3600000L
    const val ONE_MINUTE_IN_MILLIS = 60000L

    const val MIN_ANIM_REFRESH_RATE = 30f

    const val URL_DUCK_SEARCH = "https://duck.co/?q="

    const val DIGITAL_WELLBEING_PACKAGE_NAME = "com.google.android.apps.wellbeing"
    const val DIGITAL_WELLBEING_ACTIVITY = "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
    const val DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME = "com.samsung.android.forest"
    const val DIGITAL_WELLBEING_SAMSUNG_ACTIVITY = "com.samsung.android.forest.launcher.LauncherActivity"
}