package com.suryayt.music

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BackgroundYouTubeWebView(context: Context) : WebView(context) {
    override fun onWindowVisibilityChanged(visibility: Int) {
        // Keep Chromium media pipeline active even when Activity is minimized or screen is off
        super.onWindowVisibilityChanged(View.VISIBLE)
    }
}

class YouTubeBridge(
    private val onReadyCb: () -> Unit,
    private val onStateCb: (Int) -> Unit,
    private val onProgressCb: (Float, Float) -> Unit,
    private val onErrorCb: (Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun notifyReady() {
        mainHandler.post { onReadyCb() }
    }

    @JavascriptInterface
    fun notifyState(state: Int) {
        mainHandler.post { onStateCb(state) }
    }

    @JavascriptInterface
    fun notifyProgress(currentTime: Float, duration: Float) {
        mainHandler.post { onProgressCb(currentTime, duration) }
    }

    @JavascriptInterface
    fun notifyError(code: Int) {
        mainHandler.post { onErrorCb(code) }
    }
}

object PlaybackEngine {
    var queue by mutableStateOf(CURATED_STATIONS.first().tracks)
    var queueIndex by mutableIntStateOf(0)
    val currentTrack: Track? get() = queue.getOrNull(queueIndex)

    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(false)
    var currentTime by mutableFloatStateOf(0f)
    var duration by mutableFloatStateOf(0f)
    var shuffle by mutableStateOf(false)
    var repeatMode by mutableStateOf(RepeatMode.ALL)
    var playbackRate by mutableFloatStateOf(1.0f)
    var streamQuality by mutableStateOf(StreamQuality.HIGH)
    var eqPreset by mutableStateOf(EqPreset.FLAT)
    var playerError by mutableStateOf<String?>(null)
    var activeStationId by mutableStateOf<String?>(null)
    var activeStationMood by mutableStateOf<String?>(null)
    var activeContextTitle by mutableStateOf("New Tamil Hits")
    var isExpandingPlaylist by mutableStateOf(false)
    var priorityCount by mutableIntStateOf(0)
    var sleepRemainingSec by mutableIntStateOf(0)
    var sleepEndOfTrack by mutableStateOf(false)

    private var webView: BackgroundYouTubeWebView? = null
    private var appStore: LocalStore? = null
    private var isReady = false
    private var pendingVideoId: String? = null
    private var onServiceSync: (() -> Unit)? = null
    private var onProgressSync: (() -> Unit)? = null
    private var onStationExpanded: ((String, List<Track>) -> Unit)? = null
    private var onTrackRecorded: ((List<Track>) -> Unit)? = null
    private var onEqPresetApplied: ((EqPreset) -> Unit)? = null
    private var onNotice: ((String) -> Unit)? = null
    private var lastProgressNotifyMs = 0L
    private var expandCycle = 0
    private var consecutiveErrors = 0
    private val playedShuffleIds = mutableSetOf<String>()
    private val expandScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var sleepJob: kotlinx.coroutines.Job? = null
    private var errorSkipJob: kotlinx.coroutines.Job? = null

    fun setServiceSyncListener(listener: (() -> Unit)?) {
        onServiceSync = listener
    }

    fun setProgressSyncListener(listener: (() -> Unit)?) {
        onProgressSync = listener
    }

    fun setStationExpandedListener(listener: ((String, List<Track>) -> Unit)?) {
        onStationExpanded = listener
    }

    fun setTrackRecordedListener(listener: ((List<Track>) -> Unit)?) {
        onTrackRecorded = listener
    }

    fun setEqPresetAppliedListener(listener: ((EqPreset) -> Unit)?) {
        onEqPresetApplied = listener
    }

    fun setNoticeListener(listener: ((String) -> Unit)?) {
        onNotice = listener
    }

    fun ensureStore(appContext: Context): LocalStore {
        return appStore ?: LocalStore(appContext.applicationContext).also { appStore = it }
    }

    private fun recordCurrentTrackInStore(context: Context? = null) {
        val track = currentTrack ?: return
        val store = context?.let { ensureStore(it) } ?: appStore ?: return
        val updated = store.recordRecentlyPlayed(track)
        onTrackRecorded?.invoke(updated)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(appContext: Context): BackgroundYouTubeWebView {
        ensureStore(appContext)
        webView?.let { return it }

        val wv = BackgroundYouTubeWebView(appContext.applicationContext).apply {
            setBackgroundColor(Color.parseColor("#121212"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(
                YouTubeBridge(
                    onReadyCb = {
                        isReady = true
                        val toLoad = pendingVideoId ?: currentTrack?.videoId
                        pendingVideoId = null
                        if (toLoad != null && isPlaying) {
                            loadVideoInternal(toLoad)
                        }
                    },
                    onStateCb = { state ->
                        when (state) {
                            1 -> {
                                errorSkipJob?.cancel()
                                consecutiveErrors = 0
                                playerError = null
                                isPlaying = true
                                isBuffering = false
                                recordCurrentTrackInStore()
                                onServiceSync?.invoke()
                            }
                            2 -> {
                                isPlaying = false
                                isBuffering = false
                                onServiceSync?.invoke()
                            }
                            3 -> {
                                isBuffering = true
                                onServiceSync?.invoke()
                            }
                            0 -> {
                                isPlaying = false
                                isBuffering = false
                                handleEnded()
                            }
                        }
                    },
                    onProgressCb = { t, d ->
                        val prevDur = duration
                        currentTime = t
                        if (d > 0f) duration = d
                        val now = System.currentTimeMillis()
                        if ((d > 0f && prevDur <= 0f) || now - lastProgressNotifyMs >= 1000L) {
                            lastProgressNotifyMs = now
                            onProgressSync?.invoke()
                        }
                    },
                    onErrorCb = { code ->
                        isPlaying = false
                        isBuffering = false
                        consecutiveErrors += 1
                        val msg = when (code) {
                            101, 150, 153 -> "Track embed restricted — playing next song"
                            100 -> "Track unavailable — playing next song"
                            else -> "Track skipped (error $code)"
                        }
                        if (queue.size > 1 && consecutiveErrors <= 4) {
                            playerError = null
                            onNotice?.invoke(msg)
                            onServiceSync?.invoke()
                            errorSkipJob?.cancel()
                            errorSkipJob = expandScope.launch {
                                kotlinx.coroutines.delay(900)
                                nextTrack(null)
                            }
                        } else {
                            playerError = msg
                            onServiceSync?.invoke()
                        }
                    }
                ),
                "SuryaAndroid"
            )
            loadDataWithBaseURL(
                "https://surya-yt-music.cloud.run",
                PLAYER_HTML,
                "text/html",
                "UTF-8",
                null
            )
        }
        webView = wv
        return wv
    }

    fun attachToContainer(container: ViewGroup, appContext: Context) {
        val wv = getOrCreateWebView(appContext)
        if (wv.parent !== container) {
            (wv.parent as? ViewGroup)?.removeView(wv)
            container.addView(
                wv,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            wv.onResume()
            wv.resumeTimers()
        }
    }

    fun playStation(context: Context, station: Station, shuffled: Boolean) {
        shuffle = shuffled
        val list = if (shuffled) station.tracks.shuffled() else station.tracks
        if (list.isNotEmpty()) {
            playTrackNow(
                context = context,
                track = list.first(),
                newQueue = list,
                stationId = station.id,
                stationMood = station.mood,
                contextTitle = station.name
            )
        }
    }

    fun playTrackNow(
        context: Context,
        track: Track,
        newQueue: List<Track>? = null,
        stationId: String? = null,
        stationMood: String? = null,
        contextTitle: String? = null
    ) {
        ensureStore(context)
        playerError = null
        if (!newQueue.isNullOrEmpty()) {
            activeStationId = stationId
            activeStationMood = stationMood
            activeContextTitle = contextTitle ?: stationMood ?: "Queue"
            playedShuffleIds.clear()
            priorityCount = 0
            val idx = newQueue.indexOfFirst { it.videoId == track.videoId }.coerceAtLeast(0)
            queue = newQueue
            queueIndex = idx
        } else {
            val existing = queue.indexOfFirst { it.videoId == track.videoId }
            if (existing >= 0) {
                queueIndex = existing
            } else {
                val updated = queue.toMutableList()
                val insertAt = if (updated.isEmpty()) 0 else (queueIndex + 1).coerceAtMost(updated.size)
                updated.add(insertAt, track)
                queue = updated
                queueIndex = insertAt
            }
        }
        playedShuffleIds.add(track.videoId)
        currentTime = 0f
        duration = 0f
        isPlaying = true
        SuryaPlaybackService.startOrUpdate(context.applicationContext)
        loadVideoInternal(track.videoId)
        checkAndExpandQueue()
    }

    fun jumpToIndex(context: Context, idx: Int) {
        ensureStore(context)
        val track = queue.getOrNull(idx) ?: return
        playerError = null
        queueIndex = idx
        playedShuffleIds.add(track.videoId)
        currentTime = 0f
        duration = 0f
        isPlaying = true
        SuryaPlaybackService.startOrUpdate(context.applicationContext)
        loadVideoInternal(track.videoId)
        checkAndExpandQueue()
    }

    fun enqueue(context: Context, track: Track) {
        ensureStore(context)
        if (queue.isEmpty()) {
            playTrackNow(context, track, listOf(track), contextTitle = "Queue")
            return
        }
        val updated = queue.toMutableList()
        val insertAt = (queueIndex + 1 + priorityCount).coerceAtMost(updated.size)
        updated.add(insertAt, track)
        queue = updated
        priorityCount += 1
        onServiceSync?.invoke()
    }

    fun enqueueNext(context: Context, track: Track) {
        ensureStore(context)
        if (queue.isEmpty()) {
            playTrackNow(context, track, listOf(track), contextTitle = "Queue")
            return
        }
        val updated = queue.toMutableList()
        val insertAt = (queueIndex + 1).coerceAtMost(updated.size)
        updated.add(insertAt, track)
        queue = updated
        priorityCount += 1
        onServiceSync?.invoke()
    }

    fun removeQueueAt(idx: Int) {
        if (idx !in queue.indices) return
        if (idx > queueIndex && idx <= queueIndex + priorityCount) {
            priorityCount = (priorityCount - 1).coerceAtLeast(0)
        }
        val updated = queue.toMutableList()
        updated.removeAt(idx)
        queue = updated
        if (updated.isEmpty()) {
            queueIndex = 0
            priorityCount = 0
            stopAll()
        } else if (idx < queueIndex) {
            queueIndex = (queueIndex - 1).coerceAtLeast(0)
        } else if (idx == queueIndex) {
            queueIndex = queueIndex.coerceAtMost(updated.lastIndex)
        }
        onServiceSync?.invoke()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex || fromIndex !in queue.indices || toIndex !in queue.indices) return
        val updated = queue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        queue = updated
        queueIndex = when {
            fromIndex == queueIndex -> toIndex
            fromIndex < queueIndex && toIndex >= queueIndex -> queueIndex - 1
            fromIndex > queueIndex && toIndex <= queueIndex -> queueIndex + 1
            else -> queueIndex
        }
        onServiceSync?.invoke()
    }

    fun togglePlay(context: Context) {
        ensureStore(context)
        if (currentTrack == null) return
        if (isPlaying) {
            pause()
        } else {
            SuryaPlaybackService.startOrUpdate(context.applicationContext)
            play()
        }
    }

    fun play() {
        isPlaying = true
        exec("window.suryaPlay && window.suryaPlay();")
        onServiceSync?.invoke()
    }

    fun pause() {
        isPlaying = false
        exec("window.suryaPause && window.suryaPause();")
        onServiceSync?.invoke()
    }

    fun nextTrack(context: Context? = null) {
        if (queue.isEmpty()) return
        val nextIdx = if (priorityCount > 0 && queueIndex + 1 < queue.size) {
            priorityCount -= 1
            queueIndex + 1
        } else if (shuffle && queue.size > 1) {
            val unplayed = queue.indices.filter { idx ->
                idx != queueIndex && !playedShuffleIds.contains(queue[idx].videoId)
            }
            if (unplayed.isNotEmpty()) {
                unplayed.random()
            } else {
                playedShuffleIds.clear()
                currentTrack?.let { playedShuffleIds.add(it.videoId) }
                ((0 until queue.size).filter { it != queueIndex }).random()
            }
        } else {
            when {
                queueIndex + 1 < queue.size -> queueIndex + 1
                repeatMode == RepeatMode.ALL -> 0
                else -> return
            }
        }
        queueIndex = nextIdx
        queue.getOrNull(nextIdx)?.let { playedShuffleIds.add(it.videoId) }
        currentTime = 0f
        duration = 0f
        isPlaying = true
        context?.let { SuryaPlaybackService.startOrUpdate(it.applicationContext) }
        loadVideoInternal(queue[nextIdx].videoId)
        onServiceSync?.invoke()
        checkAndExpandQueue()
    }

    private fun checkAndExpandQueue() {
        if (queue.isEmpty()) return
        if (shuffle) {
            val unplayedCount = queue.count { !playedShuffleIds.contains(it.videoId) }
            if (unplayedCount <= 2) {
                expandPlaylistQueue()
            }
        } else {
            val remaining = queue.size - 1 - queueIndex
            if (remaining <= 2) {
                expandPlaylistQueue()
            }
        }
    }

    private fun expandPlaylistQueue() {
        if (isExpandingPlaylist) return
        isExpandingPlaylist = true
        val mood = activeStationMood
        val stId = activeStationId
        val cycle = expandCycle++
        val artistHint = currentTrack?.artist?.takeIf { it.isNotBlank() && it != "YouTube" }
        val titleHint = currentTrack?.title
            ?.replace(Regex("""\([^)]*\)|\[[^\]]*\]|\|.*"""), " ")
            ?.trim()
            ?.take(32)
            ?.takeIf { it.isNotBlank() }

        val dynamicQueries = listOfNotNull(
            artistHint?.let { "$it tamil hit song" },
            titleHint?.let { "$it similar tamil song" }
        )
        val pool = dynamicQueries + when (mood) {
            "Romantic" -> listOf(
                "tamil romantic melody love song official",
                "tamil love hit song sid sriram pradeep kumar",
                "gv prakash harris jayaraj tamil melody song",
                "karthik naresh iyer tamil love melody",
                "tamil evergreen melody video song"
            )
            "Energetic" -> listOf(
                "tamil kuthu dance hit song official anirudh",
                "tamil mass beat song vijay ajith rajinikanth",
                "tamil fast beat dance song dsp thaman",
                "hiphop tamizha santhosh narayanan tamil dance",
                "tamil party dance hit song"
            )
            "ARR" -> listOf(
                "ar rahman tamil hit song official",
                "ar rahman tamil melody classic song",
                "ar rahman vinnaithaandi varuvaaya alaipayuthey song",
                "ar rahman tamil 2000s 2010s hit song",
                "ar rahman tamil dance melody official"
            )
            "Yuvan" -> listOf(
                "yuvan shankar raja hit tamil song",
                "yuvan shankar raja melody song tamil",
                "paiyaa mankatha 7g rainbow colony song",
                "yuvan shankar raja love melody video song",
                "yuvan shankar raja mass tamil track"
            )
            else -> listOf(
                "latest tamil hit song 2025 2026 official",
                "trending tamil song anirudh sai abhyankkar",
                "tamil new movie hit song official video",
                "gv prakash anirudh sai abhyankkar tamil song",
                "tamil hit melody and dance tracks"
            )
        }
        val query = pool[cycle % pool.size]
        expandScope.launch {
            SuryaApi.searchYouTube(query, allowJukebox = false)
                .onSuccess { fetched ->
                    val existingIds = queue.map { it.videoId }.toHashSet()
                    val fresh = fetched.filterNot { existingIds.contains(it.videoId) }.take(12)
                    if (fresh.isNotEmpty()) {
                        queue = queue + fresh
                        stId?.let { id -> onStationExpanded?.invoke(id, fresh) }
                        onNotice?.invoke("Added ${fresh.size} new songs to $activeContextTitle")
                        onServiceSync?.invoke()
                    }
                }
            isExpandingPlaylist = false
        }
    }

    fun prevTrack(context: Context? = null) {
        if (queue.isEmpty()) return
        val prevIdx = if (queueIndex > 0) queueIndex - 1 else queue.lastIndex
        queueIndex = prevIdx
        currentTime = 0f
        duration = 0f
        isPlaying = true
        context?.let { SuryaPlaybackService.startOrUpdate(it.applicationContext) }
        loadVideoInternal(queue[prevIdx].videoId)
        onServiceSync?.invoke()
    }

    fun seekTo(seconds: Float) {
        currentTime = seconds
        exec("window.suryaSeek && window.suryaSeek($seconds);")
    }

    fun setRate(rate: Float) {
        playbackRate = rate
        exec("window.suryaRate && window.suryaRate($rate);")
    }

    fun setQuality(quality: StreamQuality) {
        streamQuality = quality
        exec("window.suryaQuality && window.suryaQuality('${quality.ytLevel}');")
        onServiceSync?.invoke()
    }

    fun setEq(preset: EqPreset) {
        eqPreset = preset
        onEqPresetApplied?.invoke(preset)
    }

    fun setVolume(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        exec("window.suryaVolume && window.suryaVolume($clamped);")
    }

    fun setSleepMinutes(minutes: Int) {
        sleepJob?.cancel()
        sleepEndOfTrack = false
        if (minutes <= 0) {
            sleepRemainingSec = 0
            return
        }
        sleepRemainingSec = minutes * 60
        sleepJob = expandScope.launch {
            while (sleepRemainingSec > 0) {
                kotlinx.coroutines.delay(1000L)
                sleepRemainingSec -= 1
            }
            pause()
            onNotice?.invoke("Sleep timer finished — playback paused")
        }
    }

    fun setSleepAfterSong() {
        sleepJob?.cancel()
        sleepRemainingSec = 0
        sleepEndOfTrack = true
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepRemainingSec = 0
        sleepEndOfTrack = false
    }

    fun stopAll() {
        isPlaying = false
        isBuffering = false
        exec("window.suryaPause && window.suryaPause();")
        onServiceSync?.invoke()
    }

    private fun handleEnded() {
        if (sleepEndOfTrack) {
            sleepEndOfTrack = false
            pause()
            onNotice?.invoke("Paused at end of track (Sleep Timer)")
            return
        }
        if (repeatMode == RepeatMode.ONE) {
            seekTo(0f)
            play()
        } else {
            nextTrack(null)
        }
    }

    private fun loadVideoInternal(videoId: String) {
        if (!isReady) {
            pendingVideoId = videoId
            return
        }
        exec("window.suryaLoad && window.suryaLoad('$videoId', '${streamQuality.ytLevel}');")
    }

    private fun exec(js: String) {
        webView?.post {
            webView?.onResume()
            webView?.resumeTimers()
            webView?.evaluateJavascript(js, null)
        }
    }

    private val PLAYER_HTML = """
        <!DOCTYPE html>
        <html>
          <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">
            <style>
              html, body, #player {
                margin: 0;
                padding: 0;
                width: 100%;
                height: 100%;
                background: #121212;
                overflow: hidden;
              }
            </style>
          </head>
          <body>
            <div id="player"></div>
            <script>
              try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; } });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; } });
              } catch (e) {}
            </script>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
              var player = null;
              var timer = null;
              function onYouTubeIframeAPIReady() {
                player = new YT.Player('player', {
                  width: '100%',
                  height: '100%',
                  playerVars: {
                    autoplay: 0,
                    controls: 1,
                    modestbranding: 1,
                    rel: 0,
                    playsinline: 1,
                    origin: 'https://surya-yt-music.cloud.run'
                  },
                  events: {
                    onReady: function() {
                      try {
                        if (player && player.unMute) player.unMute();
                        if (player && player.setVolume) player.setVolume(100);
                      } catch (e) {}
                      SuryaAndroid.notifyReady();
                      if (timer) clearInterval(timer);
                      timer = setInterval(function() {
                        if (player && player.getCurrentTime && player.getDuration) {
                          var t = player.getCurrentTime() || 0;
                          var d = player.getDuration() || 0;
                          SuryaAndroid.notifyProgress(t, d);
                        }
                      }, 450);
                    },
                    onStateChange: function(e) {
                      SuryaAndroid.notifyState(e.data);
                    },
                    onError: function(e) {
                      SuryaAndroid.notifyError(e.data);
                    }
                  }
                });
              }
              window.suryaLoad = function(id, quality) {
                if (player && player.loadVideoById) {
                  try { if (player.unMute) player.unMute(); } catch (e) {}
                  player.loadVideoById({ videoId: id, suggestedQuality: quality || 'default' });
                }
              };
              window.suryaQuality = function(quality) {
                if (player && player.setPlaybackQuality) {
                  player.setPlaybackQuality(quality || 'default');
                }
              };
              window.suryaPlay = function() {
                if (player && player.playVideo) {
                  try { if (player.unMute) player.unMute(); } catch (e) {}
                  player.playVideo();
                }
              };
              window.suryaPause = function() {
                if (player && player.pauseVideo) player.pauseVideo();
              };
              window.suryaSeek = function(sec) {
                if (player && player.seekTo) player.seekTo(sec, true);
              };
              window.suryaRate = function(rate) {
                if (player && player.setPlaybackRate) player.setPlaybackRate(rate);
              };
              window.suryaVolume = function(pct) {
                if (player && player.setVolume) player.setVolume(pct);
              };
            </script>
          </body>
        </html>
    """.trimIndent()
}
