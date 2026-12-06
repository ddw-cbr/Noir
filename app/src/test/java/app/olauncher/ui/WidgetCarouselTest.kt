package app.olauncher.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.olauncher.MainActivity
import app.olauncher.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class WidgetCarouselTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = Prefs(context)

    @Test
    fun firstWidgetStandsAlone() {
        prefs.widgets = emptyList()
        WidgetOps.addToCarousel(prefs, HomeWidgets.WEATHER)
        assertEquals(listOf(HomeWidgets.WEATHER), prefs.widgets)
    }

    @Test
    fun newWidgetJoinsTheCarouselAndIsShown() {
        prefs.widgets = listOf(HomeWidgets.WEATHER, HomeWidgets.NOTE)
        WidgetOps.addToCarousel(prefs, "sys:12")
        assertEquals(listOf("stack:weather|sys:12", HomeWidgets.NOTE), prefs.widgets)
        val members = listOf(HomeWidgets.WEATHER, "sys:12")
        assertEquals(1, prefs.getInt(HomeWidgets.stackPageKey(members), 0))

        WidgetOps.addToCarousel(prefs, HomeWidgets.CALENDAR)
        assertEquals(listOf("stack:weather|sys:12|calendar", HomeWidgets.NOTE), prefs.widgets)
    }

    @Test
    fun existingStackIsPreferred() {
        prefs.widgets = listOf(HomeWidgets.NOTE, "stack:weather|calendar")
        WidgetOps.addToCarousel(prefs, "sys:5")
        assertEquals(listOf(HomeWidgets.NOTE, "stack:weather|calendar|sys:5"), prefs.widgets)
    }

    @Test
    fun takeOutOfCarousel() {
        prefs.widgets = listOf("stack:weather|sys:12|calendar")
        WidgetOps.takeOutOfStack(prefs, "sys:12")
        assertEquals(listOf("stack:weather|calendar", "sys:12"), prefs.widgets)
        WidgetOps.takeOutOfStack(prefs, HomeWidgets.CALENDAR)
        assertEquals(listOf(HomeWidgets.WEATHER, HomeWidgets.CALENDAR, "sys:12"), prefs.widgets)
    }

    @Test
    fun removedTaskWidgetsAndTokensAreCleanedUp() {
        prefs.widgets = listOf("stack:gtasks|mstodo", "stack:weather|gtasks", HomeWidgets.NOTE)
        context.getSharedPreferences("noir.accounts", Context.MODE_PRIVATE).edit().putString("google", "token").commit()
        Robolectric.buildActivity(MainActivity::class.java).setup().use {
            assertEquals(listOf(HomeWidgets.WEATHER, HomeWidgets.NOTE), prefs.widgets)
            assertFalse(context.getSharedPreferences("noir.accounts", Context.MODE_PRIVATE).contains("google"))
        }
    }
}
