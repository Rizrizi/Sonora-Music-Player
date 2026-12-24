package com.sonora.player

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Retrieves user-requested lyrics from LRCLIB.
 * The service returns synced LRC when available, otherwise plain text.
 */
object LyricsRepository {
    suspend fun fetch(track: Track): String? = withContext(Dispatchers.IO) {
        val params = buildList {
            add("track_name=" + encode(track.title))
            add("artist_name=" + encode(track.artist))
            if (track.album.isNotBlank()) add("album_name=" + encode(track.album))
            if (track.duration > 0L) add("duration=" + (track.duration / 1000L))
        }.joinToString("&")
        val connection = URL("https://lrclib.net/api/get?$params").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "SonoraMusicPlayer/1.0 (Android)")
            if (connection.responseCode !in 200..299) {
                null
            } else {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                json.optString("syncedLyrics").takeIf { it.isNotBlank() }
                    ?: json.optString("plainLyrics").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
