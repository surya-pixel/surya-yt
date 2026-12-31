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
    var playerError by mutableStateOf<String?>(null)

    private var webView: BackgroundYouTubeWebView? = null
    private var isReady = false
    private var pendingVideoId: String? = null
    private var onServiceSync: (() -> Unit)? = null
    private var onProgressSync: (() -> Unit)? = null
    private var lastProgressNotifyMs = 0L

    fun setServiceSyncListener(listener: (() -> Unit)?) {
        onServiceSync = listener
    }

    fun setProgressSyncListener(listener: (() -> Unit)?) {
        onProgressSync = listener
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(appContext: Context): BackgroundYouTubeWebView {
        webView?.let { return it }

        val wv = BackgroundYouTubeWebView(appContext.applicationContext).apply {
            setBackgroundColor(Color.parseColor("#07080D"))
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
                                isPlaying = true
                                isBuffering = false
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
                        playerError = when (code) {
                            101, 150 -> "Uploader restricted embedded playback for this track."
                            100 -> "This YouTube track is unavailable or private."
                            else -> "Playback error (code $code)."
                        }
                        onServiceSync?.invoke()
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
        }
        wv.onResume()
        wv.resumeTimers()
    }

    fun playTrackNow(context: Context, track: Track, newQueue: List<Track>? = null) {
        playerError = null
        if (!newQueue.isNullOrEmpty()) {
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
        currentTime = 0f
        duration = 0f
        isPlaying = true
        SuryaPlaybackService.startOrUpdate(context.applicationContext)
        loadVideoInternal(track.videoId)
    }

    fun jumpToIndex(context: Context, idx: Int) {
        val track = queue.getOrNull(idx) ?: return
        playerError = null
        queueIndex = idx
        currentTime = 0f
        duration = 0f
        isPlaying = true
        SuryaPlaybackService.startOrUpdate(context.applicationContext)
        loadVideoInternal(track.videoId)
    }

    fun togglePlay(context: Context) {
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
        val nextIdx = when {
            shuffle && queue.size > 1 -> ((0 until queue.size).filter { it != queueIndex }).random()
            queueIndex + 1 < queue.size -> queueIndex + 1
            repeatMode == RepeatMode.ALL -> 0
            else -> return
        }
        queueIndex = nextIdx
        currentTime = 0f
        duration = 0f
        isPlaying = true
        context?.let { SuryaPlaybackService.startOrUpdate(it.applicationContext) }
        loadVideoInternal(queue[nextIdx].videoId)
        onServiceSync?.invoke()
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

    fun stopAll() {
        isPlaying = false
        isBuffering = false
        exec("window.suryaPause && window.suryaPause();")
        onServiceSync?.invoke()
    }

    private fun handleEnded() {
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
                background: #07080D;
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
                  player.loadVideoById({ videoId: id, suggestedQuality: quality || 'default' });
                }
              };
              window.suryaQuality = function(quality) {
                if (player && player.setPlaybackQuality) {
                  player.setPlaybackQuality(quality || 'default');
                }
              };
              window.suryaPlay = function() {
                if (player && player.playVideo) player.playVideo();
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
            </script>
          </body>
        </html>
    """.trimIndent()
}
