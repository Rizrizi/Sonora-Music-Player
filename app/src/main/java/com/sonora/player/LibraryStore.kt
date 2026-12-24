package com.sonora.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local-only persistence layer. No account or network required. */
class LibraryStore(context: Context) {
    private val prefs = context.getSharedPreferences("sonora_library", Context.MODE_PRIVATE)

    fun favorites(): Set<Long> =
        prefs.getStringSet("favorites", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun toggleFavorite(id: Long): Set<Long> {
        val next = favorites().toMutableSet().apply { if (!add(id)) remove(id) }
        prefs.edit().putStringSet("favorites", next.map(Long::toString).toSet()).apply()
        return next
    }

    fun playCounts(): Map<Long, Int> {
        val json = runCatching { JSONObject(prefs.getString("play_counts", "{}") ?: "{}") }.getOrDefault(JSONObject())
        return buildMap {
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                key.toLongOrNull()?.let { put(it, json.optInt(key, 0)) }
            }
        }
    }

    fun recordPlay(id: Long): Map<Long, Int> {
        val counts = playCounts().toMutableMap()
        counts[id] = (counts[id] ?: 0) + 1
        val json = JSONObject()
        counts.forEach { (key, value) -> json.put(key.toString(), value) }
        prefs.edit().putString("play_counts", json.toString()).apply()
        return counts
    }

    fun playlists(): Map<String, Set<Long>> {
        val json = runCatching { JSONObject(prefs.getString("playlists", "{}") ?: "{}") }.getOrDefault(JSONObject())
        return buildMap {
            val keys = json.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val array = json.optJSONArray(name) ?: JSONArray()
                put(name, (0 until array.length()).mapNotNull { array.optLong(it).takeIf { id -> id > 0L } }.toSet())
            }
        }
    }

    fun createPlaylist(name: String): Map<String, Set<Long>> {
        val current = playlists().toMutableMap()
        if (name.isNotBlank()) current.putIfAbsent(name.trim(), emptySet())
        savePlaylists(current)
        return current
    }

    fun addToPlaylist(name: String, id: Long): Map<String, Set<Long>> {
        val current = playlists().toMutableMap()
        current[name] = current[name].orEmpty() + id
        savePlaylists(current)
        return current
    }

    private fun savePlaylists(value: Map<String, Set<Long>>) {
        val json = JSONObject()
        value.forEach { (name, ids) ->
            val array = JSONArray()
            ids.forEach { id -> array.put(id) }
            json.put(name, array)
        }
        prefs.edit().putString("playlists", json.toString()).apply()
    }
}
