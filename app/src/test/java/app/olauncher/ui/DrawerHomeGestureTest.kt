package app.olauncher.ui

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.appcompat.widget.SearchView
import androidx.navigation.findNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Open the app list, then go home with the system gesture (a HOME intent arrives while the
 * list is still settling). The launcher must not crash: a crashing home app makes Android ask
 * which home app to use.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xxhdpi")
class DrawerHomeGestureTest {

    private fun launch(): Pair<MainActivity, org.robolectric.android.controller.ActivityController<MainActivity>> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        val store = FolderStore(context)
        listOf("Amazon", "Bolt", "Chrome", "Drive", "Maps", "Viber", "Банка", "Телефон").forEach { store.create(it) }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        return controller.get() to controller
    }

    private fun goHome(controller: org.robolectric.android.controller.ActivityController<MainActivity>) {
        controller.newIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        controller.pause().stop()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        controller.start().resume()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }

    @Test
    fun homeGestureRightAfterOpeningTheList() {
        val (activity, controller) = launch()
        activity.findNavController(R.id.nav_host_fragment).navigate(R.id.appListFragment)
        // No idle: go home while the list is still being filled in
        goHome(controller)
        assertEquals(R.id.mainFragment, activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
    }

    @Test
    fun homeGestureWhileTyping() {
        val (activity, controller) = launch()
        activity.findNavController(R.id.nav_host_fragment).navigate(R.id.appListFragment)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        activity.findViewById<SearchView>(R.id.search).setQuery("b", false)
        goHome(controller)
        assertEquals(R.id.mainFragment, activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
    }

    @Test
    fun homeGestureAfterTheListSettled() {
        val (activity, controller) = launch()
        activity.findNavController(R.id.nav_host_fragment).navigate(R.id.appListFragment)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        goHome(controller)
        assertEquals(R.id.mainFragment, activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
    }
}
