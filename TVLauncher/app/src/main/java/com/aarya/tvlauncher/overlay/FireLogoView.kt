package com.aarya.tvlauncher.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import com.aarya.tvlauncher.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Circular logo with a rising-ember fire effect, drawn in a plain [View] so it
 * can live inside a WindowManager overlay (always-on-top over other apps).
 */
class FireLogoView(context: Context, private val showFire: Boolean = true) : View(context) {

    private val dp = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 1f, resources.displayMetrics,
    )
    private val logoR = 30 * dp          // circular logo radius
    private val glowR = 46 * dp          // fire glow radius
    private val riseH = 44 * dp          // ember travel height

    private val logo: Bitmap by lazy { circularLogo() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emberPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setOnClickListener { performLogoClick() }
        postInvalidateOnAnimation()
    }

    private fun circularLogo(): Bitmap {
        val src = BitmapFactory.decodeResource(resources, R.drawable.logo)
        val size = (logoR * 2).toInt()
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val path = Path().apply {
            addCircle(logoR, logoR, logoR, Path.Direction.CW)
        }
        c.clipPath(path)
        val scale = size.toFloat() / minOf(src.width, src.height)
        val w = src.width * scale
        val h = src.height * scale
        val scaled = Bitmap.createScaledBitmap(src, w.toInt(), h.toInt(), true)
        c.drawBitmap(scaled, (size - w) / 2f, (size - h) / 2f, paint)
        return out
    }

    private fun performLogoClick() {
        val intent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) context.startActivity(intent)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = SystemClock.uptimeMillis() / 1000f
        val cx = width / 2f
        val cy = height / 2f + 4 * dp

        if (showFire) {
            // Flickering fire glow behind the logo.
            val flicker = 1f + 0.05f * sin(t * 9f) + 0.03f * sin(t * 23f + 1.7f)
            paint.shader = RadialGradient(
                cx, cy + logoR * 0.45f, glowR * flicker,
                intArrayOf(
                    Color.argb(220, 124, 45, 18),
                    Color.argb(200, 234, 88, 12),
                    Color.argb(110, 249, 115, 22),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.55f, 0.8f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(cx, cy + logoR * 0.45f, glowR * flicker, paint)
            paint.shader = null
        }

        // Accent ring around the logo.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        paint.color = Color.argb(180, 253, 186, 116)
        canvas.drawCircle(cx, cy, logoR, paint)
        paint.style = Paint.Style.FILL

        // Logo on top of the glow.
        canvas.drawBitmap(logo, cx - logoR, cy - logoR, paint)

        if (showFire) {
            // Embers rising around the logo.
            for (i in 0 until EMBER_COUNT) {
                val seed = i * 2654435761L
                val speed = 0.55f + ((seed ushr 8) and 0xFFL).toFloat() / 255f * 0.5f
                val p = (t * speed + (seed and 0xFFFFL).toFloat() / 65535f) % 1f
                val angle = PI + ((seed ushr 16) and 0xFFL).toFloat() / 255f * PI
                val wobble = sin(t * 6f + i.toFloat()) * 4 * dp
                val x = cx + cos(angle).toFloat() * logoR * 1.05f + wobble
                val y = cy + logoR * 0.8f - p * riseH
                emberPaint.color = when {
                    p < 0.35f -> Color.argb(((1f - p) * 235).toInt(), 253, 224, 71)
                    p < 0.7f -> Color.argb(((1f - p) * 235).toInt(), 251, 146, 60)
                    else -> Color.argb(((1f - p) * 235).toInt(), 239, 68, 68)
                }
                canvas.drawCircle(x, y, (1f - p * 0.6f) * 2.6f * dp + 0.8f * dp, emberPaint)
            }
            postInvalidateOnAnimation()
        }
    }

    private companion object {
        const val EMBER_COUNT = 40
    }
}
