package com.aarya.tvlauncher.util

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val posterCache = LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(100)

/** Async remote-image painter with an in-memory cache. Returns null while loading/failed. */
@Composable
fun rememberUrlPainter(url: String): Painter? {
    var bitmap by remember(url) { mutableStateOf(posterCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap != null || url.isBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                try {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()?.asImageBitmap()
        }
        if (loaded != null) {
            posterCache.put(url, loaded)
            bitmap = loaded
        }
    }
    return bitmap?.let(::BitmapPainter)
}
