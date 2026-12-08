package com.aarya.tvlauncher.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Always-on-top bottom-center subtitle bar for translated captions. */
class SubtitleOverlay(context: Context) : LinearLayout(context) {

    private val dp = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 1f, resources.displayMetrics,
    )
    private val textView = TextView(context)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        val h = (16 * dp).toInt()
        val v = (10 * dp).toInt()
        setPadding(h, v, h, v)
        background = GradientDrawable().apply {
            setColor(0xCC050607.toInt())
            cornerRadius = 12 * dp
        }

        textView.apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        addView(textView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    /** Large caption text while speech is being translated. */
    fun show(text: String) {
        textView.text = text
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        textView.setTextColor(Color.WHITE)
        visibility = VISIBLE
    }

    /** Small idle status line ("CC · Telugu") — keeps the strip always on top. */
    fun status(label: String) {
        textView.text = "CC · $label"
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        textView.setTextColor(0xB3FFFFFF.toInt())
        visibility = VISIBLE
    }

    fun hide() {
        visibility = GONE
    }
}
