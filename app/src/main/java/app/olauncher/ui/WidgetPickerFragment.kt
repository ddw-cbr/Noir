package app.olauncher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Process
import app.olauncher.MainActivity
import app.olauncher.R
import java.text.Collator

/** Lists the widgets installed apps offer. */
class WidgetPickerFragment : ListFragmentBase() {

    override fun render() {
        clear()
        setHeader(getString(R.string.android_widgets), getString(R.string.android_widgets_description))
        val packageManager = requireContext().packageManager
        val collator = Collator.getInstance()
        val providers = AppWidgetManager.getInstance(requireContext()).installedProviders
            .filter { it.profile == Process.myUserHandle() }
            .map { info -> Triple(info, appLabel(info), info.loadLabel(packageManager).orEmpty()) }
            .sortedWith(compareBy(collator, { "${it.second} ${it.third}" }))
        if (providers.isEmpty()) binding.items.addView(text(getString(R.string.no_widgets), dim = true))
        providers.forEach { (info, app, label) ->
            val title = if (label.isBlank() || label == app) app else "$app  ·  $label"
            addRow(binding.items, title, size(info)) {
                (activity as? MainActivity)?.addSystemWidget(info)
            }
        }
    }

    private fun appLabel(info: AppWidgetProviderInfo): String = try {
        val pm = requireContext().packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
    } catch (e: Exception) {
        info.provider.packageName
    }

    private fun size(info: AppWidgetProviderInfo): String {
        val density = resources.displayMetrics.density
        // Rough cell count, same formula as AOSP launchers (70dp per cell minus 30dp padding)
        val columns = (((info.minWidth / density) + 30) / 70).toInt().coerceAtLeast(1)
        val rows = (((info.minHeight / density) + 30) / 70).toInt().coerceAtLeast(1)
        return "${columns}×${rows}"
    }
}
