package app.olauncher.helper

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogBaseBinding

/**
 * Shows a popup menu hanging off the end edge of this view.
 * [configure] can add or tweak items before the menu is shown.
 */
fun View.showPopupMenu(
    @MenuRes menuRes: Int = 0,
    configure: (Menu) -> Unit = {},
    onItemClick: (MenuItem) -> Unit,
): PopupMenu {
    val popup = PopupMenu(context, this, Gravity.END)
    if (menuRes != 0) popup.menuInflater.inflate(menuRes, popup.menu)
    configure(popup.menu)
    popup.setOnMenuItemClickListener { item ->
        onItemClick(item)
        true
    }
    popup.show()
    return popup
}

/**
 * App dialog: shows without bringing back a hidden status bar, and blurs the
 * screen behind it on Android 12+, fading blur and dialog out together on dismiss.
 */
class OlDialog(context: Context) : AlertDialog(context) {

    private var blur: WindowBlur? = null

    fun showRespectingStatusBar() {
        val window = window
        if (window == null || Prefs(context).showStatusBar) {
            show()
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            show()
            window.hideStatusBar()
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        }
        blur = window?.let { WindowBlur(it).apply { fadeIn() } }
    }

    override fun dismiss() {
        val blur = blur ?: return super.dismiss()
        this.blur = null
        blur.fadeOut { super.dismiss() }
    }
}

/**
 * Builds a dialog using the app's own layout: a title row with a close icon,
 * an optional [message] or custom [content], and a text [action] at the end.
 * [content] receives the container so the inflated view keeps its XML margins.
 */
fun Context.createDialog(
    @StringRes title: Int,
    @StringRes action: Int,
    @StringRes message: Int = 0,
    @StringRes neutral: Int = 0,
    onNeutral: () -> Unit = {},
    onAction: () -> Unit = {},
    content: ((ViewGroup) -> View)? = null,
): OlDialog {
    val dialog = OlDialog(this)
    val binding = DialogBaseBinding.inflate(LayoutInflater.from(dialog.context))
    binding.tvTitle.setText(title)
    binding.tvAction.setText(action)
    if (message != 0) {
        binding.tvMessage.setText(message)
        binding.tvMessage.isVisible = true
    }
    if (neutral != 0) {
        binding.tvNeutral.setText(neutral)
        binding.tvNeutral.isVisible = true
    }
    content?.let {
        binding.contentContainer.addView(it(binding.contentContainer))
        binding.contentContainer.isVisible = true
    }
    dialog.setView(binding.root)
    binding.ivClose.setOnClickListener { dialog.dismiss() }
    binding.tvNeutral.setOnClickListener {
        onNeutral()
        dialog.dismiss()
    }
    binding.tvAction.setOnClickListener {
        onAction()
        dialog.dismiss()
    }
    return dialog
}

/** Title with a close icon, a message and a single action. */
fun Context.showMessageDialog(
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes action: Int,
    onAction: () -> Unit,
): OlDialog {
    val dialog = createDialog(title, action, message = message, onAction = onAction)
    dialog.showRespectingStatusBar()
    return dialog
}

/**
 * Dialog with a single text field. [onTextChanged] can fill [options] (e.g. search results);
 * the returned dialog is already shown.
 */
fun Context.showInputDialog(
    @StringRes title: Int,
    @StringRes hint: Int,
    initial: String = "",
    @StringRes action: Int = app.olauncher.R.string.save,
    multiLine: Boolean = false,
    onTextChanged: ((String, ViewGroup, OlDialog) -> Unit)? = null,
    onAction: (String) -> Unit,
): OlDialog {
    var input: android.widget.EditText? = null
    lateinit var dialog: OlDialog
    dialog = createDialog(
        title = title,
        action = action,
        onAction = { onAction(input?.text?.toString()?.trim().orEmpty()) },
    ) { container ->
        val binding = app.olauncher.databinding.DialogInputBinding.inflate(LayoutInflater.from(container.context), container, false)
        input = binding.input
        binding.input.setHint(hint)
        binding.input.setText(initial)
        binding.input.setSelection(initial.length)
        if (!multiLine) {
            binding.input.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            binding.input.maxLines = 1
            binding.input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            binding.input.setOnEditorActionListener { _, _, _ ->
                onAction(binding.input.text.toString().trim())
                dialog.dismiss()
                true
            }
        }
        FontManager.apply(binding.input)
        if (onTextChanged != null) {
            binding.input.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    onTextChanged(s.toString(), binding.options, dialog)
                }
            })
        }
        binding.root
    }
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    dialog.showRespectingStatusBar()
    input?.requestFocus()
    return dialog
}

/** A simple list of choices in the app's dialog style. */
fun Context.showChoiceDialog(
    @StringRes title: Int,
    choices: List<String>,
    onChoice: (Int) -> Unit,
): OlDialog {
    lateinit var dialog: OlDialog
    dialog = createDialog(title = title, action = app.olauncher.R.string.close) { container ->
        android.widget.LinearLayout(container.context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(0, 12.dpToPx(), 0, 0)
            choices.forEachIndexed { index, choice ->
                addView(android.widget.TextView(context, null, 0, app.olauncher.R.style.TextSmall).apply {
                    text = choice
                    setPadding(0, 12.dpToPx(), 8.dpToPx(), 12.dpToPx())
                    FontManager.apply(this)
                    setOnClickListener {
                        dialog.dismiss()
                        onChoice(index)
                    }
                })
            }
        }
    }
    dialog.showRespectingStatusBar()
    return dialog
}
