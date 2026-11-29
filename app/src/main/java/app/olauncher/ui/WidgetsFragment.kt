package app.olauncher.ui

import androidx.navigation.fragment.findNavController
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.helper.showChoiceDialog
import app.olauncher.helper.showInputDialog

/** Add, order, style and remove home screen widgets. */
class WidgetsFragment : ListFragmentBase() {

    override fun render() {
        clear()
        setHeader(getString(R.string.widgets), getString(R.string.widgets_description))
        val widgets = prefs.widgets
        widgets.forEachIndexed { index, id ->
            val systemId = HomeWidgets.systemWidgetId(id)
            val value = if (systemId != null) styleName(prefs.getSystemWidgetStyle(systemId)) else null
            addRow(binding.items, HomeWidgets.label(requireContext(), id), value) { showWidgetMenu(index, id) }
        }
        if (widgets.isEmpty())
            binding.items.addView(text(getString(R.string.no_widgets), dim = true))

        addRow(
            binding.actions,
            getString(R.string.widget_position),
            getString(if (prefs.widgetPosition == Constants.WidgetPosition.ABOVE_APPS) R.string.above_apps else R.string.below_apps)
        ) {
            prefs.widgetPosition = if (prefs.widgetPosition == Constants.WidgetPosition.ABOVE_APPS)
                Constants.WidgetPosition.BELOW_APPS else Constants.WidgetPosition.ABOVE_APPS
            changed()
        }
        addAction(R.string.add_widget) { showAddMenu() }
    }

    private fun changed() {
        viewModel.refreshWidgets()
        render()
    }

    private fun styleName(style: Int) = getString(
        when (style) {
            Constants.SystemWidgetStyle.MONOCHROME -> R.string.style_monochrome
            Constants.SystemWidgetStyle.MONOCHROME_INVERTED -> R.string.style_inverted
            else -> R.string.style_original
        }
    )

    private fun showAddMenu() {
        val available = HomeWidgets.BUILT_IN.filterNot { it in prefs.widgets }
        val choices = available.map { "${HomeWidgets.label(requireContext(), it)}  ·  ${getString(descriptionOf(it))}" } +
                getString(R.string.android_widget)
        requireContext().showChoiceDialog(R.string.add_widget, choices) { choice ->
            if (choice < available.size) {
                prefs.widgets = prefs.widgets + available[choice]
                if (available[choice] == HomeWidgets.WEATHER && !prefs.hasWeatherLocation)
                    findNavController().navigate(R.id.action_widgetsFragment_to_settingsFragment)
                changed()
            } else findNavController().navigate(R.id.action_widgetsFragment_to_widgetPickerFragment)
        }
    }

    private fun descriptionOf(id: String) = when (id) {
        HomeWidgets.WEATHER -> R.string.widget_weather_description
        HomeWidgets.CALENDAR -> R.string.widget_calendar_description
        HomeWidgets.MUSIC -> R.string.widget_music_description
        HomeWidgets.ALARM -> R.string.widget_alarm_description
        HomeWidgets.BATTERY -> R.string.widget_battery_description
        else -> R.string.widget_note_description
    }

    private fun showWidgetMenu(index: Int, id: String) {
        val systemId = HomeWidgets.systemWidgetId(id)
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        if (index > 0) actions += getString(R.string.move_up) to { move(index, -1) }
        if (index < prefs.widgets.size - 1) actions += getString(R.string.move_down) to { move(index, 1) }
        if (systemId != null) {
            actions += getString(R.string.taller) to { resize(systemId, 24) }
            actions += getString(R.string.shorter) to { resize(systemId, -24) }
            actions += "${getString(R.string.style)}: ${getString(R.string.style_original)}" to {
                setStyle(systemId, Constants.SystemWidgetStyle.ORIGINAL)
            }
            actions += "${getString(R.string.style)}: ${getString(R.string.style_monochrome)}" to {
                setStyle(systemId, Constants.SystemWidgetStyle.MONOCHROME)
            }
            actions += "${getString(R.string.style)}: ${getString(R.string.style_inverted)}" to {
                setStyle(systemId, Constants.SystemWidgetStyle.MONOCHROME_INVERTED)
            }
        }
        if (id == HomeWidgets.NOTE) actions += getString(R.string.edit) to {
            requireContext().showInputDialog(R.string.widget_note, R.string.note_hint, prefs.noteText, multiLine = true) {
                prefs.noteText = it
                changed()
            }
        }
        actions += getString(R.string.remove) to { remove(id) }
        requireContext().showChoiceDialog(R.string.widget, actions.map { it.first }) { actions[it].second() }
    }

    private fun move(index: Int, offset: Int) {
        val list = prefs.widgets.toMutableList()
        val target = index + offset
        if (target !in list.indices) return
        list.add(target, list.removeAt(index))
        prefs.widgets = list
        changed()
    }

    private fun resize(appWidgetId: Int, deltaDp: Int) {
        val current = prefs.getSystemWidgetHeightDp(appWidgetId, 120)
        prefs.setSystemWidgetHeightDp(appWidgetId, (current + deltaDp).coerceIn(48, 600))
        changed()
    }

    private fun setStyle(appWidgetId: Int, style: Int) {
        prefs.setSystemWidgetStyle(appWidgetId, style)
        changed()
    }

    private fun remove(id: String) {
        HomeWidgets.systemWidgetId(id)?.let { systemId ->
            runCatching { (activity as? MainActivity)?.appWidgetHost?.deleteAppWidgetId(systemId) }
        }
        prefs.widgets = prefs.widgets - id
        changed()
    }
}
