package app.olauncher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Process
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.helper.FontManager
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

/**
 * Visual widget picker: Noir's own widgets first, then every app's widgets grouped by app,
 * each shown as a card with its real preview (supplied by the app itself).
 */
class WidgetPickerFragment : ListFragmentBase() {

    private val previewHeight get() = 120.dpToPx()
    private var query = ""

    override fun onViewCreated(view: View, savedInstanceState: android.os.Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Search field under the title; it stays while the list below is rebuilt
        val search = android.widget.EditText(requireContext(), null, 0, R.style.TextSmall).apply {
            hint = getString(R.string.widget_search_hint)
            setHintTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
            setTextColor(requireContext().getColorFromAttr(R.attr.primaryColor))
            backgroundTintList = android.content.res.ColorStateList.valueOf(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
            isSingleLine = true
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            FontManager.apply(this, prefs)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    query = s?.toString()?.trim().orEmpty()
                    render()
                }
            })
        }
        binding.content.addView(search, 2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 16.dpToPx()
        })
    }

    private fun matches(vararg texts: String) =
        query.isBlank() || texts.any { app.olauncher.helper.appLabelMatches(it, query) || it.contains(query, ignoreCase = true) }

    override fun render() {
        clear()
        setHeader(getString(R.string.add_widget).removePrefix("+ "), getString(R.string.widget_picker_description))

        // ---- Noir's own widgets
        val ownAvailable = HomeWidgets.BUILT_IN.filterNot { it in HomeWidgets.allMembers(prefs.widgets) }
            .filter { matches("Noir", HomeWidgets.label(requireContext(), it)) }
        if (ownAvailable.isNotEmpty()) {
            sectionHeader("Noir", null)
            addCards(ownAvailable.map { id ->
                Card(HomeWidgets.label(requireContext(), id), getString(descriptionOf(id)), { frame -> noirPreview(frame, id) }) {
                    addOwnWidget(id)
                }
            })
        }

        // ---- Widgets from installed apps, grouped by app
        val pm = requireContext().packageManager
        val collator = Collator.getInstance()
        val providers = AppWidgetManager.getInstance(requireContext()).installedProviders
            .filter { it.profile == Process.myUserHandle() }
        val byApp = providers.groupBy { it.provider.packageName }
            .map { (pkg, infos) -> Triple(pkg, appLabel(pkg), infos) }
            // A matching app shows all its widgets; otherwise only the widgets whose name matches
            .map { (pkg, app, infos) -> Triple(pkg, app, if (matches(app)) infos else infos.filter { matches(it.loadLabel(pm).orEmpty()) }) }
            .filter { it.third.isNotEmpty() }
            .sortedWith(compareBy(collator) { it.second })
        byApp.forEach { (pkg, app, infos) ->
            sectionHeader(app, runCatching { pm.getApplicationIcon(pkg) }.getOrNull())
            addCards(infos.sortedBy { it.minWidth * it.minHeight }.map { info ->
                val label = info.loadLabel(pm).orEmpty().ifBlank { app }
                Card(label, size(info), { frame -> appPreview(frame, info) }) {
                    (activity as? MainActivity)?.addSystemWidget(info)
                }
            })
        }
        if (ownAvailable.isEmpty() && byApp.isEmpty())
            binding.items.addView(text(getString(if (query.isBlank()) R.string.no_widgets else R.string.no_results), dim = true))
    }

    private class Card(val title: String, val subtitle: String, val preview: (FrameLayout) -> Unit, val onPick: () -> Unit)

    // ---------- Layout ----------

    private fun sectionHeader(title: String, icon: Drawable?) {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 28.dpToPx(), 0, 10.dpToPx())
        }
        if (icon != null) row.addView(ImageView(requireContext()).apply {
            setImageDrawable(icon)
            layoutParams = LinearLayout.LayoutParams(26.dpToPx(), 26.dpToPx()).apply { marginEnd = 12.dpToPx() }
        })
        row.addView(text(title).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f) })
        binding.items.addView(row)
    }

    /** Two cards per row */
    private fun addCards(cards: List<Card>) {
        cards.chunked(2).forEach { pair ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, 14.dpToPx())
            }
            pair.forEachIndexed { i, card ->
                row.addView(cardView(card), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i == 0) marginEnd = 7.dpToPx() else marginStart = 7.dpToPx()
                })
            }
            if (pair.size == 1) row.addView(View(requireContext()), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = 7.dpToPx() })
            binding.items.addView(row)
        }
    }

    private fun cardView(card: Card): View {
        val frame = FrameLayout(requireContext()).apply {
            background = GradientDrawable().apply {
                cornerRadius = 16.dpToPx().toFloat()
                setColor(0xFF111111.toInt())
                setStroke(1.dpToPx(), 0xFF2E2E2E.toInt())
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, previewHeight)
        }
        card.preview(frame)
        val pick = View.OnClickListener { card.onPick() }
        // Transparent cover so the widget inside the preview never takes the tap
        frame.addView(View(requireContext()).apply {
            setOnClickListener(pick)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        })
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            addView(frame)
            addView(text(card.title).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                maxLines = 2
                setPadding(4.dpToPx(), 8.dpToPx(), 4.dpToPx(), 0)
            })
            addView(text(card.subtitle, dim = true).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 2
                setPadding(4.dpToPx(), 2.dpToPx(), 4.dpToPx(), 0)
            })
            setOnClickListener(pick)
        }
    }

    // ---------- Previews ----------

    /** Sample content in the same style the widget has on the home screen */
    private fun noirPreview(frame: FrameLayout, id: String) {
        val lines: List<Pair<String, Boolean>> = when (id) {
            HomeWidgets.WEATHER -> listOf("7°" to true)
            HomeWidgets.CALENDAR -> listOf(getString(R.string.preview_calendar_1) to true, getString(R.string.preview_calendar_2) to true)
            HomeWidgets.GTASKS, HomeWidgets.MSTODO -> listOf(
                getString(R.string.preview_task_list) to false,
                "○  " + getString(R.string.preview_task_1) to true,
                "○  " + getString(R.string.preview_task_2) to true,
            )
            HomeWidgets.MUSIC -> listOf(
                getString(R.string.preview_music_title) to true,
                getString(R.string.preview_music_artist) to false,
                "${getString(R.string.music_previous)}   ${getString(R.string.music_pause)}   ${getString(R.string.music_next)}" to false,
            )
            HomeWidgets.ALARM -> listOf(getString(R.string.alarm_at, getString(R.string.preview_alarm_time)) to true)
            HomeWidgets.BATTERY -> listOf(getString(R.string.battery_percent, 84) to true)
            else -> listOf(getString(R.string.note_hint) to true)
        }
        val column = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10.dpToPx(), 0, 10.dpToPx(), 0)
        }
        lines.forEach { (line, primary) ->
            column.addView(TextView(requireContext(), null, 0, R.style.TextDefault).apply {
                text = line
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (primary) (if (id == HomeWidgets.WEATHER) 30f else 15f) else 12f)
                if (!primary) setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans80))
                typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
                FontManager.apply(this, prefs)
            })
        }
        frame.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /**
     * The app's own preview: on Android 12+ its live preview layout, otherwise its preview image,
     * and if it has neither, the app icon.
     */
    private fun appPreview(frame: FrameLayout, info: AppWidgetProviderInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.previewLayout != 0) {
            try {
                // Plain context: widget layouts reject the launcher's own view types
                val plain = android.view.ContextThemeWrapper(requireContext().applicationContext, android.R.style.Theme_DeviceDefault)
                val view = RemoteViews(info.provider.packageName, info.previewLayout).apply(plain, frame)
                fitInto(frame, view, info)
                return
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        val image = ImageView(requireContext()).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(10.dpToPx(), 10.dpToPx(), 10.dpToPx(), 10.dpToPx())
        }
        frame.addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val context = requireContext().applicationContext
        val density = resources.displayMetrics.densityDpi
        viewLifecycleOwner.lifecycleScope.launch {
            val drawable = withContext(Dispatchers.IO) {
                runCatching { info.loadPreviewImage(context, density) }.getOrNull()
                    ?: runCatching { info.loadIcon(context, density) }.getOrNull()
            }
            image.setImageDrawable(drawable)
        }
    }

    /** Lays the live preview out at the widget's own size and scales it down to fit the card */
    private fun fitInto(frame: FrameLayout, view: View, info: AppWidgetProviderInfo) {
        val w = info.minWidth.takeIf { it > 0 } ?: 250.dpToPx()
        val h = info.minHeight.takeIf { it > 0 } ?: 110.dpToPx()
        frame.addView(view, FrameLayout.LayoutParams(w, h))
        view.pivotX = 0f
        view.pivotY = 0f
        frame.post {
            val scale = minOf(frame.width.toFloat() / w, frame.height.toFloat() / h, 1f)
            view.scaleX = scale
            view.scaleY = scale
            view.translationX = (frame.width - w * scale) / 2f
            view.translationY = (frame.height - h * scale) / 2f
        }
    }

    // ---------- Actions ----------

    private fun addOwnWidget(id: String) {
        // Tasks and To Do go into one stack, so a swipe switches between them
        val partner = when (id) {
            HomeWidgets.GTASKS -> HomeWidgets.MSTODO
            HomeWidgets.MSTODO -> HomeWidgets.GTASKS
            else -> null
        }
        val partnerIndex = prefs.widgets.indexOf(partner)
        if (partner != null && partnerIndex >= 0) {
            prefs.widgets = prefs.widgets.toMutableList().also { it[partnerIndex] = HomeWidgets.stackOf(listOf(partner, id)) }
        } else prefs.widgets = prefs.widgets + id
        viewModel.refreshWidgets()
        findNavController().popBackStack()
        if (id == HomeWidgets.WEATHER && !prefs.hasWeatherLocation) findNavController().navigate(R.id.settingsFragment)
    }

    private fun descriptionOf(id: String) = when (id) {
        HomeWidgets.WEATHER -> R.string.widget_weather_description
        HomeWidgets.CALENDAR -> R.string.widget_calendar_description
        HomeWidgets.GTASKS, HomeWidgets.MSTODO -> R.string.widget_tasks_description
        HomeWidgets.MUSIC -> R.string.widget_music_description
        HomeWidgets.ALARM -> R.string.widget_alarm_description
        HomeWidgets.BATTERY -> R.string.widget_battery_description
        else -> R.string.widget_note_description
    }

    private fun appLabel(packageName: String): String = try {
        val pm = requireContext().packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (e: Exception) {
        packageName
    }

    private fun size(info: AppWidgetProviderInfo): String {
        val density = resources.displayMetrics.density
        // Rough cell count, same formula as AOSP launchers (70dp per cell minus 30dp padding)
        val columns = (((info.minWidth / density) + 30) / 70).toInt().coerceAtLeast(1)
        val rows = (((info.minHeight / density) + 30) / 70).toInt().coerceAtLeast(1)
        return "${columns}×${rows}"
    }
}
