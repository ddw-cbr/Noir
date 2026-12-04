package app.olauncher.tasks

/** Where a task list lives */
enum class TaskProvider(val id: String) {
    GOOGLE("gtasks"),
    MICROSOFT("mstodo");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }
    }
}

data class TaskList(val id: String, val title: String)

data class TaskItem(val id: String, val title: String, val recurring: Boolean = false)

/** What the widget shows for one provider; cached so the home screen draws instantly */
data class TaskSnapshot(
    val lists: List<TaskList>,
    val listId: String?,
    val tasks: List<TaskItem>,
    val time: Long,
) {
    val listTitle: String? get() = lists.firstOrNull { it.id == listId }?.title
}

/** Minimal HTTP so the providers can be tested without a network */
fun interface Http {
    /** Returns status code and body */
    fun request(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String>
}

class AuthRequiredException : Exception("Sign in needed")
class TaskApiException(code: Int, body: String) : Exception("HTTP $code: ${body.take(200)}")

object UrlHttp : Http {
    override fun request(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            // HttpURLConnection has no PATCH; both APIs accept the override header
            if (method == "PATCH") {
                connection.requestMethod = "POST"
                connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else connection.requestMethod = method
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", headers["Content-Type"] ?: "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            connection.disconnect()
        }
    }
}
