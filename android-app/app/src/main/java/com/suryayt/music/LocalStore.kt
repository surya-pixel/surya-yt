package com.suryayt.music

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("surya_yt_store", Context.MODE_PRIVATE)

    fun loadLikedTracks(): List<Track> {
        val raw = prefs.getString("liked_tracks", "[]") ?: "[]"
        return parseTrackList(JSONArray(raw))
    }

    fun saveLikedTracks(tracks: List<Track>) {
        prefs.edit().putString("liked_tracks", serializeTrackList(tracks).toString()).apply()
    }

    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString("playlists", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    Playlist(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = obj.optString("title", "Mix"),
                        tracks = parseTrackList(obj.optJSONArray("tracks") ?: JSONArray())
                    )
                )
            }
        }
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val arr = JSONArray()
        for (pl in playlists) {
            arr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("title", pl.title)
                    put("tracks", serializeTrackList(pl.tracks))
                }
            )
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    fun loadQuality(): StreamQuality {
        val name = prefs.getString("stream_quality", StreamQuality.HIGH.name)
        return StreamQuality.entries.firstOrNull { it.name == name } ?: StreamQuality.HIGH
    }

    fun saveQuality(quality: StreamQuality) {
        prefs.edit().putString("stream_quality", quality.name).apply()
    }

    fun loadRecentlyPlayed(): List<Track> {
        val raw = prefs.getString("recently_played", "[]") ?: "[]"
        return parseTrackList(JSONArray(raw))
    }

    fun recordRecentlyPlayed(track: Track): List<Track> {
        val current = loadRecentlyPlayed().filterNot { it.videoId == track.videoId }
        val updated = (listOf(track) + current).take(50)
        prefs.edit().putString("recently_played", serializeTrackList(updated).toString()).apply()
        return updated
    }

    fun clearRecentlyPlayed() {
        prefs.edit().putString("recently_played", "[]").apply()
    }

    fun loadJukeboxMode(): Boolean = prefs.getBoolean("jukebox_mode", false)

    fun saveJukeboxMode(enabled: Boolean) {
        prefs.edit().putBoolean("jukebox_mode", enabled).apply()
    }

    fun loadStationExtras(): Map<String, List<Track>> {
        val raw = prefs.getString("station_extras_v1", "{}") ?: "{}"
        val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val map = mutableMapOf<String, List<Track>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val arr = obj.optJSONArray(k) ?: continue
            map[k] = parseTrackList(arr)
        }
        return map
    }

    fun appendStationExtras(stationId: String, added: List<Track>): Map<String, List<Track>> {
        if (added.isEmpty()) return loadStationExtras()
        val current = loadStationExtras().toMutableMap()
        val existing = current[stationId].orEmpty()
        val seen = existing.map { it.videoId }.toMutableSet()
        val merged = existing.toMutableList()
        for (t in added) {
            if (seen.add(t.videoId)) merged.add(t)
        }
        current[stationId] = merged
        val root = JSONObject()
        for ((k, list) in current) {
            root.put(k, serializeTrackList(list))
        }
        prefs.edit().putString("station_extras_v1", root.toString()).apply()
        return current
    }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString("search_history_v1", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }

    fun addSearchHistory(query: String): List<String> {
        val q = query.trim()
        if (q.length < 2) return loadSearchHistory()
        val updated = (listOf(q) + loadSearchHistory().filterNot { it.equals(q, ignoreCase = true) }).take(10)
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString("search_history_v1", arr.toString()).apply()
        return updated
    }

    fun removeSearchHistory(query: String): List<String> {
        val updated = loadSearchHistory().filterNot { it.equals(query, ignoreCase = true) }
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString("search_history_v1", arr.toString()).apply()
        return updated
    }

    fun clearSearchHistory() {
        prefs.edit().putString("search_history_v1", "[]").apply()
    }

    fun loadEqPreset(): EqPreset {
        val name = prefs.getString("eq_preset_v1", EqPreset.FLAT.name)
        return EqPreset.entries.firstOrNull { it.name == name } ?: EqPreset.FLAT
    }

    fun saveEqPreset(preset: EqPreset) {
        prefs.edit().putString("eq_preset_v1", preset.name).apply()
    }

    fun exportLibraryJson(): String {
        val root = JSONObject()
        root.put("likedTracks", serializeTrackList(loadLikedTracks()))
        val plArr = JSONArray()
        for (pl in loadPlaylists()) {
            plArr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("title", pl.title)
                    put("tracks", serializeTrackList(pl.tracks))
                }
            )
        }
        root.put("playlists", plArr)
        return root.toString(2)
    }

    fun importLibraryJson(raw: String): Pair<List<Track>, List<Playlist>> {
        val obj = JSONObject(raw)
        val importedLiked = parseTrackList(obj.optJSONArray("likedTracks") ?: JSONArray())
        val mergedLiked = (importedLiked + loadLikedTracks()).distinctBy { it.videoId }
        saveLikedTracks(mergedLiked)

        val plArr = obj.optJSONArray("playlists") ?: JSONArray()
        val importedPlaylists = buildList {
            for (i in 0 until plArr.length()) {
                val p = plArr.optJSONObject(i) ?: continue
                val id = p.optString("id")
                val title = p.optString("title", "Restored Playlist")
                val tracks = parseTrackList(p.optJSONArray("tracks") ?: JSONArray())
                if (id.isNotBlank()) add(Playlist(id, title, tracks))
            }
        }
        val mergedPlaylists = (importedPlaylists + loadPlaylists()).distinctBy { it.id }
        savePlaylists(mergedPlaylists)
        return mergedLiked to mergedPlaylists
    }

    private fun parseTrackList(arr: JSONArray): List<Track> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optString("videoId")
            if (id.isNotBlank()) {
                add(
                    Track(
                        videoId = id,
                        title = obj.optString("title", "Track"),
                        artist = obj.optString("artist", "YouTube"),
                        thumbnail = obj.optString("thumbnail", "https://i.ytimg.com/vi/$id/hqdefault.jpg"),
                        duration = obj.optString("duration", "YT")
                    )
                )
            }
        }
    }

    private fun serializeTrackList(tracks: List<Track>): JSONArray {
        val arr = JSONArray()
        for (t in tracks) {
            arr.put(
                JSONObject().apply {
                    put("videoId", t.videoId)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("thumbnail", t.thumbnail)
                    put("duration", t.duration)
                }
            )
        }
        return arr
    }
}
