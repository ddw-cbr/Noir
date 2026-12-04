package app.olauncher.tasks

import org.json.JSONObject
import java.net.URLEncoder

/**
 * Google Tasks REST API. The access token comes from Google Play services
 * (see [GoogleAuth]); this class only talks to the API.
 */
class GoogleTasks(private val token: () -> String, private val http: Http = UrlHttp) {

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/tasks"
        private const val API = "https://tasks.googleapis.com/tasks/v1"
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    }

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val (code, text) = http.request(method, API + path, mapOf("Authorization" to "Bearer ${token()}"), body?.toString())
        if (code == 401) throw AuthRequiredException()
        if (code !in 200..299) throw TaskApiException(code, text)
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    fun lists(): List<TaskList> = call("GET", "/users/@me/lists?maxResults=100").optJSONArray("items").orEmpty().map {
        TaskList(it.getString("id"), it.optString("title"))
    }

    /** Open tasks, top-level ones first in Google's own order */
    fun tasks(listId: String): List<TaskItem> =
        call("GET", "/lists/${enc(listId)}/tasks?showCompleted=false&showHidden=false&maxResults=100")
            .optJSONArray("items").orEmpty()
            .filter { it.optString("title").isNotBlank() }
            .sortedWith(compareBy({ it.has("parent") }, { it.optString("position") }))
            .map { TaskItem(it.getString("id"), it.optString("title")) }

    fun add(listId: String, title: String) {
        call("POST", "/lists/${enc(listId)}/tasks", JSONObject().put("title", title))
    }

    fun complete(listId: String, taskId: String) {
        call("PATCH", "/lists/${enc(listId)}/tasks/${enc(taskId)}", JSONObject().put("status", "completed"))
    }
}
