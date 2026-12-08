package com.aarya.tvlauncher.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Always-on-top top-right widget: digital clock + logo.
 * The clock ticks once a second.
 */
class LogoClockOverlay(context: Context) : LinearLayout(context) {

    private val dp = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 1f, resources.displayMetrics,
    )
    private val clockView = TextView(context)
    private val handler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("h:mm:ss a", Locale.getDefault())

    private val ticker = object : Runnable {
        override fun run() {
            clockView.text = timeFormat.format(Date())
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        clockView.apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            val h = (10 * dp).toInt()
            val v = (6 * dp).toInt()
            setPadding(h, v, h, v)
            background = pill()
        }
        addView(clockView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        val logoSize = (68 * dp).toInt()
        addView(
            FireLogoView(context, showFire = false),
            LayoutParams(logoSize, logoSize).apply { marginStart = (4 * dp).toInt() },
        )
    }

    private fun pill() = GradientDrawable().apply {
        setColor(0xB3050607.toInt())
        cornerRadius = 18 * dp
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }
}
