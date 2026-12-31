package com.suryayt.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object SuryaApi {
    private const val BASE_URL = "https://surya-yt-music.cloud.run"

    suspend fun searchYouTube(query: String, allowJukebox: Boolean = false): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val body = getJson("$BASE_URL/api/youtube/search?q=$encoded&jukebox=$allowJukebox")
            val arr = body.optJSONArray("tracks") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val videoId = obj.optString("videoId")
                    if (videoId.isNotBlank()) {
                        add(
                            Track(
                                videoId = videoId,
                                title = obj.optString("title", "YouTube Track"),
                                artist = obj.optString("artist", "YouTube"),
                                thumbnail = obj.optString(
                                    "thumbnail",
                                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                ),
                                duration = obj.optString("duration", "YT")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchTamilFresh(): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = getJson("$BASE_URL/api/youtube/tamil-fresh")
            val arr = body.optJSONArray("tracks") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val videoId = obj.optString("videoId")
                    if (videoId.isNotBlank()) {
                        add(
                            Track(
                                videoId = videoId,
                                title = obj.optString("title", "Tamil Song"),
                                artist = obj.optString("artist", "YouTube"),
                                thumbnail = obj.optString(
                                    "thumbnail",
                                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                ),
                                duration = obj.optString("duration", "YT")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun resolveYouTubeUrl(urlOrId: String): Result<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(urlOrId.trim(), "UTF-8")
            val body = getJson("$BASE_URL/api/youtube/resolve?url=$encoded")
            val obj = body.getJSONObject("track")
            val videoId = obj.getString("videoId")
            Track(
                videoId = videoId,
                title = obj.optString("title", "YouTube Track"),
                artist = obj.optString("artist", "YouTube"),
                thumbnail = obj.optString(
                    "thumbnail",
                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                ),
                duration = obj.optString("duration", "YT")
            )
        }
    }

    suspend fun importSpotifyPlaylist(playlistUrl: String): Result<Pair<String, List<Track>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(playlistUrl.trim(), "UTF-8")
                val body = getJson("$BASE_URL/api/spotify/import?url=$encoded")
                val title = body.optString("title", "Spotify Playlist")
                val arr = body.optJSONArray("tracks") ?: return@runCatching (title to emptyList())
                val tracks = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val videoId = obj.optString("videoId")
                        if (videoId.isNotBlank()) {
                            add(
                                Track(
                                    videoId = videoId,
                                    title = obj.optString("title", "Track"),
                                    artist = obj.optString("artist", "YouTube"),
                                    thumbnail = obj.optString(
                                        "thumbnail",
                                        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                    ),
                                    duration = obj.optString("duration", "YT")
                                )
                            )
                        }
                    }
                }
                title to tracks
            }
        }

    private fun getJson(endpoint: String): JSONObject {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            val json = JSONObject(text)
            if (code !in 200..299) {
                throw IllegalStateException(json.optString("error", "Request failed ($code)"))
            }
            return json
        } finally {
            conn.disconnect()
        }
    }
}
