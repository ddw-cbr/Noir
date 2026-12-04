package app.olauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import android.view.Gravity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import app.olauncher.tasks.AccountsStore
import app.olauncher.tasks.GoogleTasks
import app.olauncher.tasks.Http
import app.olauncher.tasks.MicrosoftTodo
import app.olauncher.tasks.TaskItem
import app.olauncher.tasks.TaskList
import app.olauncher.tasks.TaskProvider
import app.olauncher.tasks.TaskSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "bg-w392dp-h850dp-xxhdpi")
class TasksTest {

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    /** Records requests and answers from a list of canned responses */
    private class FakeHttp(vararg val answers: Pair<Int, String>) : Http {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override fun request(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
            calls += Triple(method, url, body)
            return answers.getOrElse(calls.size - 1) { 200 to "{}" }
        }
    }

    @Test
    fun googleTasksParsing() {
        val http = FakeHttp(
            200 to """{"items":[{"id":"L1","title":"Моите задачи"},{"id":"L2","title":"Пазар"}]}""",
            200 to """{"items":[{"id":"t2","title":"Второ","position":"2"},{"id":"t1","title":"Първо","position":"1"},
                      {"id":"sub","title":"Подзадача","parent":"t1","position":"0"},{"id":"empty","title":""}]}""",
            200 to "{}",
        )
        val api = GoogleTasks({ "token" }, http)
        assertEquals(listOf(TaskList("L1", "Моите задачи"), TaskList("L2", "Пазар")), api.lists())
        // Top-level tasks in Google's order, then subtasks; blank ones skipped
        assertEquals(listOf("Първо", "Второ", "Подзадача"), api.tasks("L1").map { it.title })
        api.complete("L1", "t1")
        val (method, url, body) = http.calls.last()
        assertEquals("PATCH", method)
        assertTrue(url.endsWith("/lists/L1/tasks/t1"))
        assertTrue(body!!.contains("\"completed\""))
    }

    @Test
    fun microsoftSignInAndTasks() {
        val store = AccountsStore(context)
        store.msClientId = "client-123"
        val http = FakeHttp(
            200 to """{"access_token":"AT","refresh_token":"RT","expires_in":3600}""",
            200 to """{"value":[{"id":"M1","displayName":"Задачи"}]}""",
            200 to """{"value":[{"id":"x","title":"Всеки понеделник","recurrence":{"pattern":{"type":"weekly"}}},{"id":"y","title":"Еднократна"}]}""",
        )
        val todo = MicrosoftTodo(store, http)

        val url = Uri.parse(todo.signInUrl())
        assertEquals("client-123", url.getQueryParameter("client_id"))
        assertEquals("S256", url.getQueryParameter("code_challenge_method"))
        assertEquals(MicrosoftTodo.REDIRECT_URI, url.getQueryParameter("redirect_uri"))
        val state = url.getQueryParameter("state")!!

        // A redirect with the wrong state is refused
        assertEquals(false, todo.finishSignIn(Uri.parse("app.noir.launcher://auth?code=abc&state=wrong")))
        assertTrue(todo.finishSignIn(Uri.parse("app.noir.launcher://auth?code=abc&state=$state")))
        assertTrue(http.calls[0].third!!.contains("code_verifier="))
        assertTrue(store.signedIn(TaskProvider.MICROSOFT))

        assertEquals(listOf(TaskList("M1", "Задачи")), todo.lists())
        val tasks = todo.tasks("M1")
        assertEquals(listOf(TaskItem("x", "Всеки понеделник", recurring = true), TaskItem("y", "Еднократна")), tasks)
        assertTrue(http.calls.last().second.contains("status+ne+%27completed%27"))
    }

    @Test
    fun widgetLooksMinimal() {
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val store = AccountsStore(context)
        store.googleSignedIn = true
        store.msClientId = "x"
        store.msRefreshToken = "RT"
        val now = System.currentTimeMillis()
        store.saveCache(TaskProvider.GOOGLE, TaskSnapshot(
            listOf(TaskList("L1", "Моите задачи"), TaskList("L2", "Пазар")), "L1",
            listOf(TaskItem("1", "Купи хляб"), TaskItem("2", "Обади се в банката"), TaskItem("3", "Плати тока")), now
        ))
        store.saveCache(TaskProvider.MICROSOFT, TaskSnapshot(
            listOf(TaskList("M1", "Задачи")), "M1",
            listOf(TaskItem("a", "Тренировка", recurring = true), TaskItem("b", "Седмичен отчет", recurring = true)), now
        ))
        prefs.widgets = listOf(HomeWidgets.stackOf(listOf(HomeWidgets.GTASKS, HomeWidgets.MSTODO)))
        val store2 = FolderStore(context)
        listOf("Chrome", "YT Music", "Viber").forEachIndexed { i, n ->
            prefs.setHomeApp(i + 1, n, store2.create(n).packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        }
        prefs.homeAppsNum = 3

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val root = activity.window.decorView
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        fun shot(name: String) {
            val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(Color.BLACK); root.draw(this) }
            File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        shot("tasks_widget_google")
        // Second page of the stack: To Do
        fun find(v: android.view.View): WidgetStackView? = when (v) {
            is WidgetStackView -> v
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
        val stack = find(root)!!
        assertEquals(2, stack.childCount)
        stack.setPage(1)
        shot("tasks_widget_todo")
        controller.pause().stop().destroy()
    }
}
