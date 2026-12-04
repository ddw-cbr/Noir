package app.olauncher.tasks

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sign-in data and cached task lists. Kept in its own file, which is left out of settings
 * export and of Android's cloud backup, so tokens never leave the phone.
 */
class AccountsStore(context: Context) {

    companion object {
        const val FILE = "noir.accounts"
    }

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- Microsoft
    var msClientId: String
        get() = prefs.getString("MS_CLIENT_ID", "").orEmpty().trim()
        set(value) = prefs.edit { putString("MS_CLIENT_ID", value.trim()) }
    var msRefreshToken: String
        get() = prefs.getString("MS_REFRESH", "").orEmpty()
        set(value) = prefs.edit { putString("MS_REFRESH", value) }
    var msAccessToken: String
        get() = prefs.getString("MS_ACCESS", "").orEmpty()
        set(value) = prefs.edit { putString("MS_ACCESS", value) }
    var msAccessExpiry: Long
        get() = prefs.getLong("MS_EXPIRY", 0L)
        set(value) = prefs.edit { putLong("MS_EXPIRY", value) }
    var msPkceVerifier: String
        get() = prefs.getString("MS_VERIFIER", "").orEmpty()
        set(value) = prefs.edit { putString("MS_VERIFIER", value) }
    var msState: String
        get() = prefs.getString("MS_STATE", "").orEmpty()
        set(value) = prefs.edit { putString("MS_STATE", value) }

    // ---- Google (tokens come from Google Play services; we only remember that the user signed in)
    var googleSignedIn: Boolean
        get() = prefs.getBoolean("G_SIGNED_IN", false)
        set(value) = prefs.edit { putBoolean("G_SIGNED_IN", value) }

    fun signedIn(provider: TaskProvider) = when (provider) {
        TaskProvider.GOOGLE -> googleSignedIn
        TaskProvider.MICROSOFT -> msRefreshToken.isNotBlank()
    }

    fun signOut(provider: TaskProvider) = prefs.edit {
        when (provider) {
            TaskProvider.GOOGLE -> putBoolean("G_SIGNED_IN", false)
            TaskProvider.MICROSOFT -> {
                remove("MS_REFRESH"); remove("MS_ACCESS"); remove("MS_EXPIRY")
            }
        }
        remove("CACHE_${provider.id}")
        remove("LIST_${provider.id}")
    }

    /** The list the widget shows for a provider */
    fun selectedList(provider: TaskProvider): String? = prefs.getString("LIST_${provider.id}", null)
    fun selectList(provider: TaskProvider, listId: String) = prefs.edit { putString("LIST_${provider.id}", listId) }

    fun cache(provider: TaskProvider): TaskSnapshot? = try {
        prefs.getString("CACHE_${provider.id}", null)?.let { parseSnapshot(JSONObject(it)) }
    } catch (e: Exception) {
        null
    }

    fun saveCache(provider: TaskProvider, snapshot: TaskSnapshot) = prefs.edit {
        putString("CACHE_${provider.id}", JSONObject().apply {
            put("listId", snapshot.listId ?: "")
            put("time", snapshot.time)
            put("lists", JSONArray().apply { snapshot.lists.forEach { put(JSONObject().put("id", it.id).put("title", it.title)) } })
            put("tasks", JSONArray().apply {
                snapshot.tasks.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("recurring", it.recurring)) }
            })
        }.toString())
    }

    private fun parseSnapshot(json: JSONObject): TaskSnapshot {
        val lists = json.getJSONArray("lists")
        val tasks = json.getJSONArray("tasks")
        return TaskSnapshot(
            lists = (0 until lists.length()).map { lists.getJSONObject(it).let { l -> TaskList(l.getString("id"), l.getString("title")) } },
            listId = json.optString("listId").ifBlank { null },
            tasks = (0 until tasks.length()).map {
                tasks.getJSONObject(it).let { t -> TaskItem(t.getString("id"), t.getString("title"), t.optBoolean("recurring")) }
            },
            time = json.optLong("time"),
        )
    }
}
