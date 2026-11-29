package app.olauncher.ui

import app.olauncher.R
import app.olauncher.helper.FontManager

/** Pick the launcher font. Each name is shown in its own font. */
class FontPickerFragment : ListFragmentBase() {

    override fun render() {
        clear()
        setHeader(getString(R.string.font), getString(R.string.font_description))
        val weight = if (prefs.boldFont) FontManager.Weight.REGULAR else FontManager.Weight.LIGHT
        FontManager.fonts.forEach { font ->
            val typeface = FontManager.typeface(requireContext(), font, weight)
            val selected = font.id == prefs.fontId
            addRow(
                binding.items,
                "${font.label}  ·  Здравей 12:34",
                if (selected) "✓" else null,
                labelTypeface = typeface,
            ) {
                if (selected) return@addRow
                prefs.fontId = font.id
                activity?.recreate()
            }
        }
    }
}
