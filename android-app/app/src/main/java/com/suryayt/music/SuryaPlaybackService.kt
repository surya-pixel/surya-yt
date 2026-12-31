package com.suryayt.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class SuryaPlaybackService : Service() {
    private var mediaSession: MediaSessionCompat? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var cachedArtVideoId: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var fetchingVideoId: String? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "surya-yt:playback").apply {
            setReferenceCounted(false)
        }

        mediaSession = MediaSessionCompat(this, "SuryaYTMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    PlaybackEngine.play()
                    updateNotification()
                }

                override fun onPause() {
                    PlaybackEngine.pause()
                    updateNotification()
                }

                override fun onSkipToNext() {
                    PlaybackEngine.nextTrack(this@SuryaPlaybackService)
                    updateNotification()
                }

                override fun onSkipToPrevious() {
                    PlaybackEngine.prevTrack(this@SuryaPlaybackService)
                    updateNotification()
                }

                override fun onStop() {
                    PlaybackEngine.stopAll()
                    stopForegroundService()
                }
            })
            isActive = true
        }

        PlaybackEngine.setServiceSyncListener {
            updateNotification()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> PlaybackEngine.togglePlay(this)
            ACTION_NEXT -> PlaybackEngine.nextTrack(this)
            ACTION_PREV -> PlaybackEngine.prevTrack(this)
            ACTION_STOP -> {
                PlaybackEngine.stopAll()
                stopForegroundService()
                return START_NOT_STICKY
            }
        }

        PlaybackEngine.getOrCreateWebView(applicationContext)
        updateNotification()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!PlaybackEngine.isPlaying) {
            stopForegroundService()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        PlaybackEngine.setServiceSyncListener(null)
        serviceScope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        mediaSession?.release()
        super.onDestroy()
    }

    private fun stopForegroundService() {
        wakeLock?.let { if (it.isHeld) it.release() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun fetchArtworkIfNeeded(track: Track) {
        if (cachedArtVideoId == track.videoId || fetchingVideoId == track.videoId) return
        fetchingVideoId = track.videoId
        val artUrl = track.thumbnail.ifBlank { "https://i.ytimg.com/vi/${track.videoId}/hqdefault.jpg" }
        serviceScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(artUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 6000
                    }
                    try {
                        conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
            if (fetchingVideoId == track.videoId) {
                fetchingVideoId = null
            }
            if (bmp != null && PlaybackEngine.currentTrack?.videoId == track.videoId) {
                cachedArtVideoId = track.videoId
                cachedArtBitmap = bmp
                updateNotification()
            }
        }
    }

    private fun updateNotification() {
        if (PlaybackEngine.isPlaying) {
            wakeLock?.let { if (!it.isHeld) it.acquire(4 * 60 * 60 * 1000L) }
        } else {
            wakeLock?.let { if (it.isHeld) it.release() }
        }

        val track = PlaybackEngine.currentTrack
        if (track != null) {
            fetchArtworkIfNeeded(track)
        }
        val artwork = if (track != null && cachedArtVideoId == track.videoId) cachedArtBitmap else null

        val stateCode = if (PlaybackEngine.isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }

        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP
                )
                .setState(stateCode, (PlaybackEngine.currentTime * 1000).toLong(), PlaybackEngine.playbackRate)
                .build()
        )

        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track?.title ?: "surya-yt")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track?.artist ?: "YouTube Audio")
        if (artwork != null) {
            metaBuilder
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, artwork)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, artwork)
        }
        mediaSession?.setMetadata(metaBuilder.build())

        val notification = buildNotification(track, artwork)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(track: Track?, artwork: Bitmap?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionIntent(ACTION_PREV, 1)
        val playPausePending = serviceActionIntent(ACTION_PLAY_PAUSE, 2)
        val nextPending = serviceActionIntent(ACTION_NEXT, 3)
        val stopPending = serviceActionIntent(ACTION_STOP, 4)

        val playPauseIcon = if (PlaybackEngine.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (PlaybackEngine.isPlaying) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track?.title ?: "surya-yt")
            .setContentText(track?.artist ?: "YouTube Music Stream")
            .setContentIntent(openIntent)
            .setDeleteIntent(stopPending)
            .setOngoing(PlaybackEngine.isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(playPauseIcon, playPauseLabel, playPausePending)
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        if (artwork != null) {
            builder.setLargeIcon(artwork)
        }
        return builder.build()
    }

    private fun serviceActionIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, SuryaPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "surya-yt Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background playback controls for surya-yt"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "surya_yt_playback"
        private const val NOTIF_ID = 1001
        const val ACTION_PLAY_PAUSE = "com.suryayt.music.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.suryayt.music.ACTION_NEXT"
        const val ACTION_PREV = "com.suryayt.music.ACTION_PREV"
        const val ACTION_STOP = "com.suryayt.music.ACTION_STOP"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, SuryaPlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
