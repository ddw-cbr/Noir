package app.olauncher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A folder of apps. On the home screen and in the app list it shows up as a pseudo app. */
data class Folder(
    val id: String,
    val name: String,
    val apps: List<FolderApp>,
) {
    val packageKey: String get() = Constants.FOLDER_PACKAGE_PREFIX + id
}

data class FolderApp(
    val label: String,
    val packageName: String,
    val activityClassName: String?,
    val user: String,
    val isShortcut: Boolean,
    val shortcutId: String,
)

class FolderStore(context: Context) {

    private val prefs = Prefs(context)

    fun getAll(): List<Folder> = try {
        val array = JSONArray(prefs.foldersJson)
        (0 until array.length()).map { parseFolder(array.getJSONObject(it)) }
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }

    fun get(id: String): Folder? = getAll().firstOrNull { it.id == id }

    fun create(name: String): Folder {
        val folder = Folder(UUID.randomUUID().toString().take(8), name, emptyList())
        save(getAll() + folder)
        return folder
    }

    fun rename(id: String, name: String) = update(id) { it.copy(name = name) }

    fun delete(id: String) = save(getAll().filterNot { it.id == id })

    fun addApp(id: String, app: FolderApp) = update(id) { folder ->
        if (folder.apps.any { it.packageName == app.packageName && it.user == app.user && it.shortcutId == app.shortcutId })
            folder
        else folder.copy(apps = folder.apps + app)
    }

    fun removeApp(id: String, index: Int) = update(id) { folder ->
        folder.copy(apps = folder.apps.filterIndexed { i, _ -> i != index })
    }

    fun moveApp(id: String, index: Int, offset: Int) = update(id) { folder ->
        val target = index + offset
        if (target !in folder.apps.indices) return@update folder
        val list = folder.apps.toMutableList()
        val app = list.removeAt(index)
        list.add(target, app)
        folder.copy(apps = list)
    }

    private fun update(id: String, transform: (Folder) -> Folder) =
        save(getAll().map { if (it.id == id) transform(it) else it })

    private fun save(folders: List<Folder>) {
        val array = JSONArray()
        folders.forEach { folder ->
            val apps = JSONArray()
            folder.apps.forEach { app ->
                apps.put(JSONObject().apply {
                    put("label", app.label)
                    put("package", app.packageName)
                    put("class", app.activityClassName ?: "")
                    put("user", app.user)
                    put("isShortcut", app.isShortcut)
                    put("shortcutId", app.shortcutId)
                })
            }
            array.put(JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("apps", apps)
            })
        }
        prefs.foldersJson = array.toString()
    }

    private fun parseFolder(json: JSONObject): Folder {
        val apps = json.optJSONArray("apps") ?: JSONArray()
        return Folder(
            id = json.getString("id"),
            name = json.optString("name"),
            apps = (0 until apps.length()).map {
                val app = apps.getJSONObject(it)
                FolderApp(
                    label = app.optString("label"),
                    packageName = app.optString("package"),
                    activityClassName = app.optString("class").ifBlank { null },
                    user = app.optString("user"),
                    isShortcut = app.optBoolean("isShortcut"),
                    shortcutId = app.optString("shortcutId"),
                )
            }
        )
    }

    companion object {
        fun isFolder(packageName: String?) = packageName?.startsWith(Constants.FOLDER_PACKAGE_PREFIX) == true
        fun folderId(packageName: String) = packageName.removePrefix(Constants.FOLDER_PACKAGE_PREFIX)
    }
}
