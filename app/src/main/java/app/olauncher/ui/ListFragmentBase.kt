package app.olauncher.ui

import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.fragment.app.activityViewModels
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSimpleListBinding
import app.olauncher.helper.FontManager
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr

/** A plain, text only list screen in the style of the settings page. */
abstract class ListFragmentBase : BaseFragment() {

    protected lateinit var prefs: Prefs
    protected val viewModel: MainViewModel by activityViewModels()
    private var _binding: FragmentSimpleListBinding? = null
    protected val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSimpleListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    /** (Re)builds the screen */
    abstract fun render()

    protected fun setHeader(title: CharSequence, subtitle: CharSequence? = null) {
        binding.title.text = title
        binding.subtitle.text = subtitle
        binding.subtitle.visibility = if (subtitle.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    protected fun clear() {
        binding.items.removeAllViews()
        binding.actions.removeAllViews()
    }

    protected fun text(
        text: CharSequence,
        large: Boolean = false,
        bold: Boolean = false,
        dim: Boolean = false,
        typeface: Typeface? = null,
    ): TextView = TextView(requireContext(), null, 0, if (bold) R.style.TextSmallBold else R.style.TextSmall).apply {
        this.text = text
        if (large) {
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.text_large))
            this.typeface = Typeface.create(if (prefs.boldFont) "sans-serif" else "sans-serif-light", Typeface.NORMAL)
        }
        if (dim) setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
        if (typeface != null) this.typeface = typeface else FontManager.apply(this, prefs)
    }

    /** A settings style row: label on the start side and an optional bold value on the end side. */
    protected fun addRow(
        parent: LinearLayout,
        label: CharSequence,
        value: CharSequence? = null,
        labelTypeface: Typeface? = null,
        dim: Boolean = false,
        onLongClick: (() -> Unit)? = null,
        onClick: (() -> Unit)? = null,
    ): View {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 12.dpToPx(), 0, 12.dpToPx())
            addView(text(label, dim = dim, typeface = labelTypeface), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (value != null) addView(text(value, bold = true).apply { setPadding(16.dpToPx(), 0, 0, 0) })
            onClick?.let { click -> setOnClickListener { click() } }
            onLongClick?.let { longClick ->
                setOnLongClickListener {
                    longClick()
                    true
                }
            }
        }
        parent.addView(row)
        return row
    }

    protected fun addAction(@StringRes label: Int, onClick: () -> Unit) {
        binding.actions.addView(text(getString(label), bold = true).apply {
            setPadding(0, 12.dpToPx(), 0, 12.dpToPx())
            setOnClickListener { onClick() }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
