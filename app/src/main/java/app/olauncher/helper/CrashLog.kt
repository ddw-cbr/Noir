package app.olauncher.helper

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crash on the phone (never sent anywhere) so it can be copied from settings.
 * A crashing launcher is one reason Android asks which home app to use.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val version = appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
                File(appContext.filesDir, FILE).writeText(
                    "Noir $version\nAndroid ${android.os.Build.VERSION.RELEASE} (${android.os.Build.MODEL})\n$time\n\n$trace"
                )
            } catch (_: Exception) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = File(context.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }
}
