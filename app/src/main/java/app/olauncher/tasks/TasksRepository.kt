package app.olauncher.tasks

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One place for both providers: refresh, add and complete, always updating the cache */
class TasksRepository(context: Context, http: Http = UrlHttp) {

    private val appContext = context.applicationContext
    val store = AccountsStore(appContext)
    val microsoft = MicrosoftTodo(store, http)
    private val google = GoogleTasks({ GoogleAuth.token(appContext) }, http)

    private fun lists(p: TaskProvider) = if (p == TaskProvider.GOOGLE) google.lists() else microsoft.lists()
    private fun tasks(p: TaskProvider, list: String) = if (p == TaskProvider.GOOGLE) google.tasks(list) else microsoft.tasks(list)

    fun isStale(p: TaskProvider) = (store.cache(p)?.time ?: 0L) < System.currentTimeMillis() - 2 * 60_000

    suspend fun refresh(p: TaskProvider): TaskSnapshot = withContext(Dispatchers.IO) {
        if (!store.signedIn(p)) throw AuthRequiredException()
        val lists = lists(p)
        val listId = store.selectedList(p)?.takeIf { id -> lists.any { it.id == id } } ?: lists.firstOrNull()?.id
        val snapshot = TaskSnapshot(lists, listId, listId?.let { tasks(p, it) } ?: emptyList(), System.currentTimeMillis())
        store.saveCache(p, snapshot)
        snapshot
    }

    suspend fun add(p: TaskProvider, title: String): TaskSnapshot = withContext(Dispatchers.IO) {
        val listId = store.cache(p)?.listId ?: refresh(p).listId ?: throw IllegalStateException("No list")
        if (p == TaskProvider.GOOGLE) google.add(listId, title) else microsoft.add(listId, title)
        refresh(p)
    }

    /** Hides the task right away, then tells the server */
    suspend fun complete(p: TaskProvider, taskId: String): TaskSnapshot = withContext(Dispatchers.IO) {
        val cached = store.cache(p) ?: throw IllegalStateException("No list")
        val listId = cached.listId ?: throw IllegalStateException("No list")
        store.saveCache(p, cached.copy(tasks = cached.tasks.filterNot { it.id == taskId }))
        if (p == TaskProvider.GOOGLE) google.complete(listId, taskId) else microsoft.complete(listId, taskId)
        refresh(p)
    }

    /** Shows the next list of this provider */
    suspend fun nextList(p: TaskProvider): TaskSnapshot = withContext(Dispatchers.IO) {
        val cached = store.cache(p) ?: refresh(p)
        if (cached.lists.isEmpty()) return@withContext cached
        val index = cached.lists.indexOfFirst { it.id == cached.listId }
        store.selectList(p, cached.lists[(index + 1) % cached.lists.size].id)
        refresh(p)
    }
}
