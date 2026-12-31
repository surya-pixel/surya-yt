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
