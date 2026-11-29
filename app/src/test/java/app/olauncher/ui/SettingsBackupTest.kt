package app.olauncher.ui

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.helper.SettingsBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SettingsBackupTest {

    @Test
    fun exportThenImportRestoresSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(context)
        prefs.homeAppsNum = 9
        prefs.fontId = "jura"
        prefs.clockSizeScale = 1.5f
        prefs.hiddenApps = mutableSetOf("a|0", "b|0")
        prefs.widgets = listOf("weather", "sys:12", "note")
        prefs.setGestureAction(Constants.Gesture.UP, Constants.GestureAction.CALL_LOG)

        val file = File.createTempFile("noir", ".json")
        assertTrue(SettingsBackup.export(context, Uri.fromFile(file)))

        context.getSharedPreferences("app.olauncher", 0).edit().clear().commit()
        assertEquals(4, prefs.homeAppsNum)

        assertTrue(SettingsBackup.import(context, Uri.fromFile(file)))
        assertEquals(9, prefs.homeAppsNum)
        assertEquals("jura", prefs.fontId)
        assertEquals(1.5f, prefs.clockSizeScale)
        assertEquals(setOf("a|0", "b|0"), prefs.hiddenApps.toSet())
        assertEquals(listOf("weather", "note"), prefs.widgets) // Android widgets can't be restored
        assertEquals(Constants.GestureAction.CALL_LOG, prefs.getGestureAction(Constants.Gesture.UP))
    }

    @Test
    fun swipeLeftDefaultsToRecentCalls() {
        val prefs = Prefs(ApplicationProvider.getApplicationContext())
        assertEquals(Constants.GestureAction.CALL_LOG, prefs.getGestureAction(Constants.Gesture.LEFT))
    }
}
