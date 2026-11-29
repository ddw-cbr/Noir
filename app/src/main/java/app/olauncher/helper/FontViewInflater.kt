package app.olauncher.helper

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.TextClock
import androidx.appcompat.app.AppCompatViewInflater
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatTextView
import app.olauncher.data.Prefs

/**
 * Applies the selected font to every text view inflated from XML.
 * Registered through the theme attribute `viewInflaterClass`.
 */
@Suppress("unused")
class FontViewInflater : AppCompatViewInflater() {

    private var prefs: Prefs? = null

    private fun prefs(context: Context): Prefs = prefs ?: Prefs(context.applicationContext).also { prefs = it }

    override fun createTextView(context: Context, attrs: AttributeSet?): AppCompatTextView =
        super.createTextView(context, attrs).also { FontManager.apply(it, prefs(context)) }

    override fun createEditText(context: Context, attrs: AttributeSet?): AppCompatEditText =
        super.createEditText(context, attrs).also { FontManager.apply(it, prefs(context)) }

    override fun createButton(context: Context, attrs: AttributeSet?): AppCompatButton =
        super.createButton(context, attrs).also { FontManager.apply(it, prefs(context)) }

    override fun createView(context: Context, name: String, attrs: AttributeSet?): View? {
        if (name == "TextClock")
            return TextClock(context, attrs).also { FontManager.apply(it, prefs(context)) }
        return super.createView(context, name, attrs)
    }
}
