package com.aarya.tvlauncher.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import com.aarya.tvlauncher.BuildConfig
import com.aarya.tvlauncher.MainActivity
import com.aarya.tvlauncher.R
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Captures other apps' audio (MediaProjection playback capture), sends ~5s
 * chunks to the OpenAI translations endpoint, and shows the English result in
 * a bottom-center subtitle overlay. Requires RECORD_AUDIO + overlay permission.
 */
class CaptionService : Service() {

    private var projection: MediaProjection? = null
    private var record: AudioRecord? = null
    private var worker: Thread? = null
    private var subtitle: SubtitleOverlay? = null
    private val main = Handler(Looper.getMainLooper())
    private var lastCaptionAt = 0L
    private val hideTask = Runnable { subtitle?.status(langLabel()) }

    // Keeps the idle "CC · lang" status line fresh (picks up live lang changes).
    private val statusTicker = object : Runnable {
        override fun run() {
            if (System.currentTimeMillis() - lastCaptionAt > 6_000) {
                subtitle?.status(langLabel())
            }
            main.postDelayed(this, 3_000)
        }
    }

    private fun langLabel(): String {
        val lang = prefs.getString("caption_lang", "EN")
        return runCatching {
            com.aarya.tvlauncher.data.CaptionLang.valueOf(lang ?: "EN").label
        }.getOrDefault("English")
    }
    private val prefs by lazy {
        applicationContext.getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
    }

    @Volatile var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (running) return START_STICKY

        startForegroundWithNotification()

        val code = intent?.getIntExtra(EXTRA_RESULT_CODE, -1) ?: -1
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        if (code == -1 || data == null) { stopSelf(); return START_NOT_STICKY }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)?.also { p ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                p.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() { stopSelf() }
                }, main)
            }
        }
        if (projection == null) { stopSelf(); return START_NOT_STICKY }

        if (Settings.canDrawOverlays(this)) addSubtitleView()

        running = true
        Companion.running = true
        Companion.active.value = true
        subtitle?.status(langLabel())
        main.post(statusTicker)
        worker = Thread { captureLoop() }.also { it.start() }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        Companion.running = false
        Companion.active.value = false
        main.removeCallbacks(statusTicker)
        main.removeCallbacks(hideTask)
        worker?.join(500)
        record?.runCatching { stop() }; record?.release(); record = null
        projection?.stop(); projection = null
        subtitle?.let {
            runCatching {
                (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it)
            }
        }
        subtitle = null
        super.onDestroy()
    }

    // ---- audio capture → translate → subtitle ----

    private fun captureLoop() {
        val projection = projection ?: return
        val rec = try {
            AudioRecord.Builder()
                .setAudioPlaybackCaptureConfig(
                    AudioPlaybackCaptureConfiguration.Builder(projection)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(CHUNK_BYTES * 2)
                .build()
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord failed", e)
            showText("Captions unavailable")
            return
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            showText("Captions unavailable")
            return
        }
        record = rec
        rec.startRecording()
        showText("Listening…")

        val buf = ByteArray(CHUNK_BYTES)
        var filled = 0
        while (running) {
            val n = rec.read(buf, filled, CHUNK_BYTES - filled)
            if (n <= 0) continue
            filled += n
            if (filled >= CHUNK_BYTES) {
                filled = 0
                val pcm = buf.copyOf()
                if (peakLevel(pcm) > 300) {
                    captionFor(pcm)?.let { text ->
                        if (text.isNotBlank()) showText(text)
                    }
                }
            }
        }
    }

    private fun peakLevel(pcm: ByteArray): Int {
        val shorts = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var peak = 0
        var i = 0
        while (i < shorts.remaining()) {
            val v = abs(shorts.get(i).toInt())
            if (v > peak) peak = v
            i += 16 // subsample for speed
        }
        return peak
    }

    /** Route a chunk through translation per the chosen caption language. */
    private fun captionFor(pcm: ByteArray): String? {
        val english = toEnglish(pcm) ?: return null
        if (english.isBlank()) return null
        val lang = prefs.getString("caption_lang", "EN")
        return when (lang) {
            "EN", null -> english
            "BOTH" -> "$english\n${chatTranslate(english, "Telugu") ?: ""}".trim()
            else -> {
                val target = runCatching {
                    com.aarya.tvlauncher.data.CaptionLang.valueOf(lang).target
                }.getOrDefault("English")
                if (target == "English") english else chatTranslate(english, target)
            }
        }
    }

    /** WAV-wrap one chunk and POST to OpenAI /v1/audio/translations → English text. */
    private fun toEnglish(pcm: ByteArray): String? {
        val key = BuildConfig.OPENAI_API_KEY
        if (key.isBlank()) {
            showText("Set OPENAI_API_KEY in local.properties")
            return null
        }
        return try {
            val boundary = "cap${System.currentTimeMillis()}"
            val conn = (URL(TRANSLATE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            val body = ByteArrayOutputStream()
            fun part(s: String) = body.write(s.toByteArray())
            part("--$boundary\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\nwhisper-1\r\n")
            part("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\nContent-Type: audio/wav\r\n\r\n")
            body.write(wavHeader(pcm.size))
            body.write(pcm)
            part("\r\n--$boundary--\r\n")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code == 200) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code != 200) {
                Log.e(TAG, "translate HTTP $code: $text")
                showText("Caption error ($code)")
                return null
            }
            runCatching { JSONObject(text).optString("text") }
                .getOrNull()
                ?.ifBlank { text }
        } catch (e: Exception) {
            Log.e(TAG, "translate failed", e)
            null
        }
    }

    /** English → target language via chat completions. */
    private fun chatTranslate(english: String, target: String): String? {
        val key = BuildConfig.OPENAI_API_KEY
        if (key.isBlank()) return null
        return try {
            val payload = JSONObject().apply {
                put("model", "gpt-4o-mini")
                put("messages", org.json.JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", "Translate the user's text into $target. Reply with the $target translation only — no commentary, no quotes.")
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", english)
                    })
                })
                put("max_tokens", 200)
                put("temperature", 0.2)
            }
            val conn = (URL(CHAT_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val code = conn.responseCode
            val body = (if (code == 200) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code != 200) {
                Log.e(TAG, "chatTranslate HTTP $code: $body")
                return null
            }
            JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
        } catch (e: Exception) {
            Log.e(TAG, "chatTranslate failed", e)
            null
        }
    }

    private fun wavHeader(dataLen: Int): ByteArray {
        val out = ByteArrayOutputStream(44)
        out.write("RIFF".toByteArray())
        out.write(intLE(36 + dataLen))
        out.write("WAVEfmt ".toByteArray())
        out.write(intLE(16))            // PCM header size
        out.write(shortLE(1))           // PCM
        out.write(shortLE(1))           // mono
        out.write(intLE(SAMPLE_RATE))
        out.write(intLE(SAMPLE_RATE * 2)) // byte rate
        out.write(shortLE(2))           // block align
        out.write(shortLE(16))          // bits
        out.write("data".toByteArray())
        out.write(intLE(dataLen))
        return out.toByteArray()
    }

    private fun intLE(v: Int) = byteArrayOf(
        (v and 0xFF).toByte(), (v shr 8 and 0xFF).toByte(),
        (v shr 16 and 0xFF).toByte(), (v shr 24 and 0xFF).toByte(),
    )

    private fun shortLE(v: Int) = byteArrayOf((v and 0xFF).toByte(), (v shr 8 and 0xFF).toByte())

    private fun showText(text: String) {
        main.post {
            lastCaptionAt = System.currentTimeMillis()
            main.removeCallbacks(hideTask)
            subtitle?.show(text)
            main.postDelayed(hideTask, 7_000)
        }
    }

    // ---- overlay view ----

    private fun addSubtitleView() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = SubtitleOverlay(this)
        val margin = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 48f, resources.displayMetrics,
        ).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = margin
        }
        wm.addView(view, params)
        subtitle = view
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Captions", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val launch = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) CHANNEL_ID else "")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Live captions")
            .setContentText("Translating audio to English")
            .setContentIntent(launch)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val ACTION_STOP = "com.aarya.tvlauncher.STOP_CAPTIONS"
        private const val TAG = "CaptionService"
        private const val CHANNEL_ID = "captions"
        private const val NOTIFICATION_ID = 43
        private const val SAMPLE_RATE = 16_000
        private const val CHUNK_SECONDS = 5
        private const val CHUNK_BYTES = SAMPLE_RATE * 2 * CHUNK_SECONDS // 16-bit mono
        private const val TRANSLATE_URL = "https://api.openai.com/v1/audio/translations"
        private const val CHAT_URL = "https://api.openai.com/v1/chat/completions"

        @Volatile var running = false
            private set

        /** Compose-observable flag for the top-bar toggle indicator. */
        val active = androidx.compose.runtime.mutableStateOf(false)
    }
}
