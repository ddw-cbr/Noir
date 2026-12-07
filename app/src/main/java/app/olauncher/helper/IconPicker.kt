package app.olauncher.helper

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.olauncher.R
import app.olauncher.data.Prefs

/**
 * Grid of icons to choose from for one app: automatic, the app's own monochrome icon,
 * the icon pack's icon, its letter, then every Noir line icon (the suggested one first).
 * [onPicked] gets the stored value (null = automatic).
 */
fun Context.showIconPicker(packageName: String, label: String, onPicked: (String?) -> Unit): OlDialog {
    val prefs = Prefs(this)
    val current = prefs.getIconOverride(packageName)
    data class Option(val value: String?, val icon: Drawable, val caption: String?)

    val options = mutableListOf(Option(null, IconPack.automatic(this, prefs, packageName, label), getString(R.string.icon_automatic)))
    Arcticons.icon(this, packageName)?.let { options += Option(IconPack.OVERRIDE_ARCTICONS, it, "Arcticons") }
    IconPack.monochrome(this, packageName)?.let { options += Option(IconPack.OVERRIDE_APP, it, getString(R.string.icon_from_app)) }
    IconPack.packIcon(this, prefs.iconSource, packageName)?.let { options += Option(IconPack.OVERRIDE_PACK, it, getString(R.string.icon_from_pack)) }
    options += Option(IconPack.OVERRIDE_LETTER, IconPack.letter(this, label, prefs), getString(R.string.icon_letter))
    val suggested = IconPack.noirName(packageName, label)
    val names = NoirIcons.ALL.keys.sortedBy { if (it == suggested) "" else it }
    names.forEach { name -> IconPack.styledNoir(this, prefs, name)?.let { options += Option(IconPack.OVERRIDE_NOIR_PREFIX + name, it, null) } }

    lateinit var dialog: OlDialog
    dialog = createDialog(title = R.string.change_icon, action = R.string.close) { container ->
        val columns = 5
        val grid = GridLayout(container.context).apply {
            columnCount = columns
            alignmentMode = GridLayout.ALIGN_BOUNDS
            setPadding(0, 12.dpToPx(), 0, 0)
        }
        val selectedColor = getColorFromAttr(R.attr.primaryColor)
        options.forEach { option ->
            val item = LinearLayout(container.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(2.dpToPx(), 6.dpToPx(), 2.dpToPx(), 6.dpToPx())
                if (option.value == current) background = GradientDrawable().apply {
                    cornerRadius = 12.dpToPx().toFloat()
                    setStroke(1.dpToPx(), selectedColor)
                }
                contentDescription = option.caption ?: option.value?.removePrefix(IconPack.OVERRIDE_NOIR_PREFIX)
                setOnClickListener {
                    dialog.dismiss()
                    onPicked(option.value)
                }
            }
            item.addView(ImageView(container.context).apply {
                setImageDrawable(option.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(30.dpToPx(), 30.dpToPx()))
            option.caption?.let { caption ->
                item.addView(TextView(container.context, null, 0, R.style.TextSmall).apply {
                    text = caption
                    textSize = 9f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    setPadding(0, 4.dpToPx(), 0, 0)
                    FontManager.apply(this)
                })
            }
            grid.addView(item, GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setGravity(Gravity.FILL_HORIZONTAL)
            })
        }
        ScrollView(container.context).apply {
            addView(grid)
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.55f).toInt()
            )
        }
    }
    dialog.showRespectingStatusBar()
    return dialog
}
