package app.olauncher.ui

import android.content.Context
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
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

/** Each home app row takes the full width, so tapping beside the name opens the app too. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HomeRowTapTest {

    @Test
    fun homeAppRowsSpanTheWholeWidth() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.firstOpen = false
        prefs.launcherRestartTimestamp = System.currentTimeMillis()
        prefs.homeAlignment = Gravity.END
        val folder = FolderStore(context).create("Viber")
        prefs.setHomeApp(1, "Viber", folder.packageKey, android.os.Process.myUserHandle().toString(), null, false, "")
        prefs.homeAppsNum = 1

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val apps = activity.findViewById<LinearLayout>(R.id.homeAppsLayout)
        val row = apps.getChildAt(0) as TextView
        assertEquals("Viber", row.text.toString())
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, row.layoutParams.width)
        assertEquals(apps.width - apps.paddingLeft - apps.paddingRight, row.width)
        assertEquals(Gravity.getAbsoluteGravity(Gravity.END, row.layoutDirection), row.gravity and Gravity.HORIZONTAL_GRAVITY_MASK)
    }
}
