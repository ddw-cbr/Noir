package app.olauncher.helper

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Saves all launcher settings (home apps, gestures, folders, widgets, font…) to a JSON file and back. */
object SettingsBackup {

    private const val PREFS_FILENAME = "app.olauncher"
    private const val FORMAT = "noir-settings"

    // Device specific or temporary values that shouldn't move to another phone
    private val SKIPPED = setOf(
        "WEATHER_CACHE", "WEATHER_CACHE_TIME", "SCREEN_TIME_LAST_UPDATED",
        "LAUNCHER_RECREATE_TIMESTAMP", "LOCK_MODE", "FIRST_OPEN", "FIRST_OPEN_TIME",
    )

    fun export(context: Context, uri: Uri): Boolean = try {
        val prefs = context.getSharedPreferences(PREFS_FILENAME, 0).all
        val values = JSONObject()
        for ((key, value) in prefs) {
            if (key in SKIPPED || value == null) continue
            val entry = JSONObject()
            when (value) {
                is Boolean -> entry.put("type", "boolean").put("value", value)
                is Int -> entry.put("type", "int").put("value", value)
                is Long -> entry.put("type", "long").put("value", value)
                is Float -> entry.put("type", "float").put("value", value.toDouble())
                is String -> entry.put("type", "string").put("value", value)
                is Set<*> -> entry.put("type", "set").put("value", JSONArray(value.map { it.toString() }))
                else -> continue
            }
            values.put(key, entry)
        }
        val json = JSONObject().put("format", FORMAT).put("version", 1).put("prefs", values)
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toString(2).toByteArray()) } != null
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    fun import(context: Context, uri: Uri): Boolean = try {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IllegalStateException("Empty file")
        val json = JSONObject(text)
        require(json.optString("format") == FORMAT) { "Not a Noir settings file" }
        val values = json.getJSONObject("prefs")
        val editor = context.getSharedPreferences(PREFS_FILENAME, 0).edit()
        for (key in values.keys()) {
            if (key in SKIPPED) continue
            val entry = values.getJSONObject(key)
            when (entry.getString("type")) {
                "boolean" -> editor.putBoolean(key, entry.getBoolean("value"))
                "int" -> editor.putInt(key, entry.getInt("value"))
                "long" -> editor.putLong(key, entry.getLong("value"))
                "float" -> editor.putFloat(key, entry.getDouble("value").toFloat())
                "string" -> editor.putString(key, entry.getString("value"))
                "set" -> {
                    val array = entry.getJSONArray("value")
                    editor.putStringSet(key, (0 until array.length()).map { array.getString(it) }.toSet())
                }
            }
        }
        // Android widgets belong to this phone's widget host and can't be restored from a file
        val widgets = values.optJSONObject("WIDGETS")?.optString("value").orEmpty()
        editor.putString("WIDGETS", widgets.split(",").filter { it.isNotBlank() && !it.startsWith("sys:") }.joinToString(","))
        editor.commit()
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}
