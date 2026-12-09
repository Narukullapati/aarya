package com.aarya.tvlauncher.data

import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import com.aarya.tvlauncher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class IptvMovie(
    val streamId: Int,
    val name: String,
    val icon: String,
    val ext: String,
    val added: Long,
) {
    fun streamUrl(): String =
        "${BuildConfig.IPTV_SERVER.trimEnd('/')}/movie/" +
            "${BuildConfig.IPTV_USER}/${BuildConfig.IPTV_PASS}/$streamId.$ext"
}

private fun nextStringOrNull(reader: JsonReader): String? =
    if (reader.peek() == JsonToken.NULL) { reader.nextNull(); null } else reader.nextString()

private fun nextIntOrNull(reader: JsonReader): Int? =
    if (reader.peek() == JsonToken.NULL) { reader.nextNull(); null } else reader.nextInt()

/** Xtream Codes API client — fetches the VOD catalog, newest first. */
object IptvRepository {
    private var cache: List<IptvMovie>? = null

    fun configured(): Boolean =
        BuildConfig.IPTV_SERVER.isNotBlank() && BuildConfig.IPTV_USER.isNotBlank()

    suspend fun loadNewMovies(
        limit: Int = 40,
        onPartial: (suspend (List<IptvMovie>) -> Unit)? = null,
    ): List<IptvMovie> = withContext(Dispatchers.IO) {
        cache?.let { return@withContext it.take(limit) }
        val server = BuildConfig.IPTV_SERVER.trimEnd('/')
        val url = "$server/player_api.php" +
            "?username=${BuildConfig.IPTV_USER}" +
            "&password=${BuildConfig.IPTV_PASS}" +
            "&action=get_vod_streams"
        Log.i("TVLauncher", "VOD fetch start")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        val movies = mutableListOf<IptvMovie>()
        try {
            JsonReader(InputStreamReader(conn.inputStream)).use { reader ->
                reader.beginArray()
                while (reader.hasNext()) {
                    var id = 0
                    var name = ""
                    var icon = ""
                    var ext = "mp4"
                    var added = 0L
                    runCatching {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "stream_id" -> id = nextIntOrNull(reader) ?: 0
                                "name" -> name = nextStringOrNull(reader) ?: ""
                                "stream_icon" -> icon = nextStringOrNull(reader) ?: ""
                                "container_extension" -> ext = nextStringOrNull(reader) ?: "mp4"
                                "added" -> added = when (reader.peek()) {
                                    JsonToken.NUMBER -> reader.nextLong()
                                    JsonToken.NULL -> { reader.nextNull(); 0L }
                                    else -> reader.nextString().toLongOrNull() ?: 0L
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }.onFailure { reader.skipValue() }
                    if (id != 0 && name.isNotBlank()) movies += IptvMovie(id, name, icon, ext, added)
                    if (onPartial != null && movies.size % 1500 == 0) {
                        onPartial(movies.sortedByDescending { it.added }.take(limit))
                    }
                }
                reader.endArray()
            }
        } finally {
            conn.disconnect()
        }
        val sorted = movies.sortedByDescending { it.added }
        cache = sorted
        Log.i("TVLauncher", "VOD fetch done: ${sorted.size} movies")
        sorted.take(limit)
    }
}
