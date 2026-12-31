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

    suspend fun fetchLyrics(title: String, artist: String): Result<LyricsPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encTitle = URLEncoder.encode(title.trim(), "UTF-8")
                val encArtist = URLEncoder.encode(artist.trim(), "UTF-8")
                val body = getJson("$BASE_URL/api/youtube/lyrics?title=$encTitle&artist=$encArtist")
                val syncedRaw = body.optString("syncedLyrics", "")
                val plain = body.optString("plainLyrics", "")
                val parsed = parseLrcLines(syncedRaw)
                LyricsPayload(
                    trackName = body.optString("trackName", title),
                    artistName = body.optString("artistName", artist),
                    syncedLines = parsed,
                    plainLyrics = plain
                )
            }
        }

    private fun parseLrcLines(lrc: String): List<LyricsLine> {
        if (lrc.isBlank()) return emptyList()
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)""")
        return lrc.lines().mapNotNull { line ->
            val m = regex.find(line) ?: return@mapNotNull null
            val min = m.groupValues[1].toFloatOrNull() ?: 0f
            val sec = m.groupValues[2].toFloatOrNull() ?: 0f
            val msStr = m.groupValues[3]
            val frac = when (msStr.length) {
                3 -> (msStr.toFloatOrNull() ?: 0f) / 1000f
                2 -> (msStr.toFloatOrNull() ?: 0f) / 100f
                1 -> (msStr.toFloatOrNull() ?: 0f) / 10f
                else -> 0f
            }
            val txt = m.groupValues[4].trim()
            if (txt.isEmpty()) null else LyricsLine(min * 60f + sec + frac, txt)
        }.sortedBy { it.timeSec }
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
