package app.olauncher.helper

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.widget.TextView
import app.olauncher.data.Prefs

/**
 * Fonts the launcher can use. Every bundled font supports Cyrillic (incl. Bulgarian).
 * Variable fonts get their weight through font variation settings on Android 8+.
 */
object FontManager {

    enum class Weight(val value: Int) { LIGHT(300), REGULAR(400), BOLD(700) }

    sealed class Font(val id: String, val label: String) {
        /** One of the fonts built into Android */
        class System(id: String, label: String, val light: String, val regular: String) : Font(id, label)

        /** One variable font file with a weight axis */
        class Variable(id: String, label: String, val file: String) : Font(id, label)

        /** Separate static files per weight (missing weights fall back to [regular]) */
        class Static(
            id: String,
            label: String,
            val regular: String,
            val light: String? = null,
            val bold: String? = null,
        ) : Font(id, label)
    }

    val fonts: List<Font> = listOf(
        Font.System("system", "Roboto (System)", "sans-serif-light", "sans-serif"),
        Font.System("system_thin", "Roboto Thin", "sans-serif-thin", "sans-serif-light"),
        Font.System("system_condensed", "Roboto Condensed", "sans-serif-condensed-light", "sans-serif-condensed"),
        Font.System("system_serif", "Serif", "serif", "serif"),
        Font.System("system_mono", "Monospace", "monospace", "monospace"),
        Font.Variable("inter", "Inter", "fonts/inter.ttf"),
        Font.Variable("manrope", "Manrope", "fonts/manrope.ttf"),
        Font.Variable("montserrat", "Montserrat", "fonts/montserrat.ttf"),
        Font.Variable("raleway", "Raleway", "fonts/raleway.ttf"),
        Font.Variable("nunito", "Nunito", "fonts/nunito.ttf"),
        Font.Variable("rubik", "Rubik", "fonts/rubik.ttf"),
        Font.Variable("comfortaa", "Comfortaa", "fonts/comfortaa.ttf"),
        Font.Variable("jura", "Jura", "fonts/jura.ttf"),
        Font.Variable("exo2", "Exo 2", "fonts/exo2.ttf"),
        Font.Variable("oswald", "Oswald", "fonts/oswald.ttf"),
        Font.Static("ubuntu", "Ubuntu", "fonts/ubuntu_regular.ttf", "fonts/ubuntu_light.ttf", "fonts/ubuntu_bold.ttf"),
        Font.Static("firasans", "Fira Sans", "fonts/firasans_regular.ttf", "fonts/firasans_light.ttf", "fonts/firasans_bold.ttf"),
        Font.Static("tenorsans", "Tenor Sans", "fonts/tenorsans.ttf"),
        Font.Static("poiretone", "Poiret One", "fonts/poiretone.ttf"),
        Font.Variable("lora", "Lora", "fonts/lora.ttf"),
        Font.Variable("playfair", "Playfair Display", "fonts/playfair.ttf"),
        Font.Variable("cormorant", "Cormorant Garamond", "fonts/cormorant.ttf"),
        Font.Static("philosopher", "Philosopher", "fonts/philosopher.ttf", bold = "fonts/philosopher_bold.ttf"),
        Font.Variable("jetbrainsmono", "JetBrains Mono", "fonts/jetbrainsmono.ttf"),
        Font.Variable("robotomono", "Roboto Mono", "fonts/robotomono.ttf"),
        Font.Variable("caveat", "Caveat", "fonts/caveat.ttf"),
        Font.Static("marckscript", "Marck Script", "fonts/marckscript.ttf"),
    )

    private val cache = HashMap<String, Typeface>()

    fun fontById(id: String): Font = fonts.firstOrNull { it.id == id } ?: fonts.first()

    fun isSystemDefault(context: Context) = Prefs(context).fontId == fonts.first().id

    fun typeface(context: Context, font: Font, weight: Weight): Typeface {
        val key = "${font.id}_${weight.name}"
        cache[key]?.let { return it }
        val typeface = try {
            when (font) {
                is Font.System -> when (weight) {
                    Weight.LIGHT -> Typeface.create(font.light, Typeface.NORMAL)
                    Weight.REGULAR -> Typeface.create(font.regular, Typeface.NORMAL)
                    Weight.BOLD -> Typeface.create(font.regular, Typeface.BOLD)
                }

                is Font.Variable -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Typeface.Builder(context.assets, font.file)
                        .setFontVariationSettings("'wght' ${weight.value}")
                        .build()
                } else {
                    val base = Typeface.createFromAsset(context.assets, font.file)
                    if (weight == Weight.BOLD) Typeface.create(base, Typeface.BOLD) else base
                }

                is Font.Static -> {
                    val file = when (weight) {
                        Weight.LIGHT -> font.light ?: font.regular
                        Weight.REGULAR -> font.regular
                        Weight.BOLD -> font.bold ?: font.regular
                    }
                    val base = Typeface.createFromAsset(context.assets, file)
                    if (weight == Weight.BOLD && font.bold == null) Typeface.create(base, Typeface.BOLD) else base
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Typeface.DEFAULT
        }
        cache[key] = typeface
        return typeface
    }

    /** The selected font at any weight (100..900), for the charging "breathing" effect. Cached. */
    fun typefaceAtWeight(context: Context, prefs: Prefs, weight: Int): Typeface {
        val font = fontById(prefs.fontId)
        val key = "${font.id}_w$weight"
        cache[key]?.let { return it }
        val typeface = try {
            when (font) {
                is Font.Variable -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Typeface.Builder(context.assets, font.file).setFontVariationSettings("'wght' $weight").build()
                } else typeface(context, font, if (weight >= 600) Weight.BOLD else Weight.REGULAR)

                is Font.Static -> typeface(
                    context, font, when {
                        weight >= 600 -> Weight.BOLD
                        weight <= 350 -> Weight.LIGHT
                        else -> Weight.REGULAR
                    }
                )

                is Font.System -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    // Android picks the closest weight the system font has
                    Typeface.create(Typeface.create(font.regular, Typeface.NORMAL), weight, false)
                } else typeface(context, font, if (weight >= 600) Weight.BOLD else if (weight <= 350) Weight.LIGHT else Weight.REGULAR)
            }
        } catch (e: Exception) {
            Typeface.DEFAULT
        }
        cache[key] = typeface
        return typeface
    }

    /**
     * Replaces the typeface of [view] with the selected font, keeping its weight:
     * bold stays bold, light (the large home screen text) stays light unless "Bold font" is on.
     */
    fun apply(view: TextView, prefs: Prefs = Prefs(view.context)) {
        if (prefs.fontId == fonts.first().id) return
        val current = view.typeface
        val weight = when {
            current?.isBold == true -> Weight.BOLD
            prefs.boldFont -> Weight.REGULAR
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && current != null && current.weight < 400 -> Weight.LIGHT
            else -> Weight.REGULAR
        }
        view.typeface = typeface(view.context, fontById(prefs.fontId), weight)
    }
}
