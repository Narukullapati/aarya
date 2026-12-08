package com.aarya.tvlauncher.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/**
 * Always-on-top bottom-right widget: Wi-Fi signal bars + live
 * down/up throughput, refreshed once a second.
 */
class NetInfoOverlay(context: Context) : LinearLayout(context) {

    private val dp = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 1f, resources.displayMetrics,
    )
    private val netView = TextView(context)
    private val barsView = WifiBarsView(context)
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = context.applicationContext
        .getSharedPreferences("launcher_state", Context.MODE_PRIVATE)

    private var lastRx = TrafficStats.getTotalRxBytes()
    private var lastTx = TrafficStats.getTotalTxBytes()
    private var lastT = SystemClock.elapsedRealtime()
    // Fallback baseline if the launcher never wrote one (service started alone).
    private val baseRx0 = lastRx
    private val baseTx0 = lastTx

    private val netTicker = object : Runnable {
        override fun run() {
            updateNetInfo()
            handler.postDelayed(this, 1_000)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val h = (10 * dp).toInt()
        val v = (6 * dp).toInt()
        setPadding(h, v, h, v)
        background = GradientDrawable().apply {
            setColor(0xB3050607.toInt())
            cornerRadius = 18 * dp
        }

        netView.apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
        }
        addView(barsView, LayoutParams((16 * dp).toInt(), (14 * dp).toInt()))
        addView(netView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginStart = (7 * dp).toInt()
        })
    }

    private fun updateNetInfo() {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val online = caps != null && (
            wifi || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        )

        barsView.level = if (wifi) dbmToLevel(caps!!.signalStrength) else -1
        barsView.visibility = if (wifi) VISIBLE else GONE

        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val dt = (now - lastT).coerceAtLeast(1)
        val down = (rx - lastRx).coerceAtLeast(0) * 1000 / dt
        val up = (tx - lastTx).coerceAtLeast(0) * 1000 / dt
        lastRx = rx; lastTx = tx; lastT = now

        // Cumulative totals since the launcher was last opened.
        val baseRx = prefs.getLong("traffic_base_rx", baseRx0)
        val baseTx = prefs.getLong("traffic_base_tx", baseTx0)
        val totalDown = (rx - baseRx).coerceAtLeast(0)
        val totalUp = (tx - baseTx).coerceAtLeast(0)

        netView.text = when {
            !online -> "Offline"
            else -> {
                val label = if (wifi) "Wi-Fi" else "Eth"
                "$label ↓${fmtRate(down)} ↑${fmtRate(up)}\nΣ ↓${fmtRate(totalDown)} ↑${fmtRate(totalUp)}"
            }
        }
    }

    private fun dbmToLevel(dbm: Int): Int = when {
        dbm >= -55 -> 4
        dbm >= -65 -> 3
        dbm >= -75 -> 2
        dbm >= -85 -> 1
        else -> 0
    }

    private fun fmtRate(bps: Long): String {
        // Fixed 5-char width so the pill doesn't resize/flicker as rates change.
        val s = when {
            bps >= 1_000_000 -> String.format(Locale.US, "%.1fM", bps / 1_000_000f)
            bps >= 1_000 -> String.format(Locale.US, "%.0fK", bps / 1_000f)
            else -> "0"
        }
        return s.padStart(5)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(netTicker)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(netTicker)
        super.onDetachedFromWindow()
    }
}

/** Tiny 4-bar Wi-Fi signal indicator for the overlay. */
private class WifiBarsView(context: Context) : View(context) {

    var level: Int = -1 // -1 = hidden/no wifi; 0..4 bars lit
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    private val onPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val offPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bw = width / 7f
        for (i in 0 until 4) {
            val left = i * (bw * 2 - bw / 2f)
            val h = height * (i + 1) / 4f
            canvas.drawRoundRect(
                left, height - h, left + bw, height.toFloat(),
                bw / 3f, bw / 3f,
                if (i < level) onPaint else offPaint,
            )
        }
    }
}
