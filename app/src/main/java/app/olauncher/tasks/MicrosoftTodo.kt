package app.olauncher.tasks

import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Microsoft To Do through Microsoft Graph. Sign-in is OAuth 2.0 with PKCE in the browser
 * (personal Microsoft accounts), using the client ID of the user's own app registration.
 */
class MicrosoftTodo(private val store: AccountsStore, private val http: Http = UrlHttp) {

    companion object {
        const val REDIRECT_URI = "app.noir.launcher://auth"
        private const val AUTHORITY = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
        private const val GRAPH = "https://graph.microsoft.com/v1.0/me/todo"
        private const val SCOPES = "Tasks.ReadWrite offline_access"
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    }

    /** Builds the sign-in page address and remembers the PKCE secret for the answer */
    fun signInUrl(): String {
        val random = SecureRandom()
        val verifier = Base64.encodeToString(ByteArray(48).also { random.nextBytes(it) }, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val state = Base64.encodeToString(ByteArray(16).also { random.nextBytes(it) }, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        store.msPkceVerifier = verifier
        store.msState = state
        return "$AUTHORITY/authorize?client_id=${enc(store.msClientId)}&response_type=code" +
                "&redirect_uri=${enc(REDIRECT_URI)}&response_mode=query&scope=${enc(SCOPES)}" +
                "&code_challenge=$challenge&code_challenge_method=S256&state=$state&prompt=select_account"
    }

    /** Handles the browser coming back to Noir. Returns true when signed in. */
    fun finishSignIn(redirect: Uri): Boolean {
        val code = redirect.getQueryParameter("code") ?: return false
        if (redirect.getQueryParameter("state") != store.msState) return false
        val body = "client_id=${enc(store.msClientId)}&grant_type=authorization_code&code=${enc(code)}" +
                "&redirect_uri=${enc(REDIRECT_URI)}&code_verifier=${enc(store.msPkceVerifier)}&scope=${enc(SCOPES)}"
        saveTokens(post(body))
        store.msPkceVerifier = ""
        store.msState = ""
        return true
    }

    private fun post(form: String): JSONObject {
        val (code, text) = http.request(
            "POST", "$AUTHORITY/token", mapOf("Content-Type" to "application/x-www-form-urlencoded"), form
        )
        if (code !in 200..299) throw TaskApiException(code, text)
        return JSONObject(text)
    }

    private fun saveTokens(json: JSONObject) {
        store.msAccessToken = json.getString("access_token")
        json.optString("refresh_token").takeIf { it.isNotBlank() }?.let { store.msRefreshToken = it }
        store.msAccessExpiry = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000 - 60_000
    }

    private fun token(): String {
        if (store.msRefreshToken.isBlank() || store.msClientId.isBlank()) throw AuthRequiredException()
        if (store.msAccessToken.isNotBlank() && System.currentTimeMillis() < store.msAccessExpiry) return store.msAccessToken
        try {
            saveTokens(post("client_id=${enc(store.msClientId)}&grant_type=refresh_token&refresh_token=${enc(store.msRefreshToken)}&scope=${enc(SCOPES)}"))
        } catch (e: TaskApiException) {
            store.signOut(TaskProvider.MICROSOFT)
            throw AuthRequiredException()
        }
        return store.msAccessToken
    }

    private fun graph(method: String, path: String, body: JSONObject? = null): JSONObject {
        val (code, text) = http.request(method, GRAPH + path, mapOf("Authorization" to "Bearer ${token()}"), body?.toString())
        if (code == 401) {
            store.msAccessToken = ""
            throw AuthRequiredException()
        }
        if (code !in 200..299) throw TaskApiException(code, text)
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    fun lists(): List<TaskList> = graph("GET", "/lists").optJSONArray("value").orEmpty().map {
        TaskList(it.getString("id"), it.optString("displayName"))
    }

    fun tasks(listId: String): List<TaskItem> =
        graph("GET", "/lists/${enc(listId)}/tasks?\$filter=${enc("status ne 'completed'")}&\$top=100")
            .optJSONArray("value").orEmpty().map {
                TaskItem(it.getString("id"), it.optString("title"), recurring = it.has("recurrence") && !it.isNull("recurrence"))
            }

    fun add(listId: String, title: String) {
        graph("POST", "/lists/${enc(listId)}/tasks", JSONObject().put("title", title))
    }

    /** For a repeating task, To Do itself creates the next one */
    fun complete(listId: String, taskId: String) {
        graph("PATCH", "/lists/${enc(listId)}/tasks/${enc(taskId)}", JSONObject().put("status", "completed"))
    }
}

internal fun JSONArray?.orEmpty(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
