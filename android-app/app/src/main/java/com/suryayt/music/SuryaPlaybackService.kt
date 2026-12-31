package com.suryayt.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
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

    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var noisyReceiverRegistered = false
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private var cachedArtVideoId: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var fetchingVideoId: String? = null
    private var lastSyncedMetaVideoId: String? = null
    private var lastSyncedDurationMs: Long = -1L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && PlaybackEngine.isPlaying) {
                PlaybackEngine.pause()
                updateNotification()
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                PlaybackEngine.setVolume(100)
                if (PlaybackEngine.isPlaying) {
                    PlaybackEngine.pause()
                    updateNotification()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (PlaybackEngine.isPlaying) {
                    resumeOnFocusGain = true
                    PlaybackEngine.pause()
                    updateNotification()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                PlaybackEngine.setVolume(28)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                PlaybackEngine.setVolume(100)
                if (resumeOnFocusGain && !PlaybackEngine.isPlaying) {
                    resumeOnFocusGain = false
                    PlaybackEngine.play()
                    updateNotification()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "auromax:playback").apply {
            setReferenceCounted(false)
        }

        if (!noisyReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }

        initAudioEffects()
        applyEqPreset(PlaybackEngine.eqPreset)

        mediaSession = MediaSessionCompat(this, "AuromaxMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    requestAudioFocus()
                    PlaybackEngine.play()
                    updateNotification()
                }

                override fun onPause() {
                    resumeOnFocusGain = false
                    PlaybackEngine.pause()
                    updateNotification()
                }

                override fun onSkipToNext() {
                    requestAudioFocus()
                    PlaybackEngine.nextTrack(this@SuryaPlaybackService)
                    updateNotification()
                }

                override fun onSkipToPrevious() {
                    requestAudioFocus()
                    PlaybackEngine.prevTrack(this@SuryaPlaybackService)
                    updateNotification()
                }

                override fun onSeekTo(pos: Long) {
                    PlaybackEngine.seekTo(pos / 1000f)
                    syncMediaSessionProgress()
                }

                override fun onStop() {
                    resumeOnFocusGain = false
                    PlaybackEngine.stopAll()
                    stopForegroundService()
                }
            })
            isActive = true
        }

        PlaybackEngine.setServiceSyncListener {
            if (PlaybackEngine.isPlaying) requestAudioFocus()
            updateNotification()
        }
        PlaybackEngine.setProgressSyncListener {
            syncMediaSessionProgress()
        }
        PlaybackEngine.setEqPresetAppliedListener { preset ->
            applyEqPreset(preset)
        }
    }

    private fun initAudioEffects() {
        runCatching {
            equalizer = Equalizer(0, 0).apply { enabled = true }
        }
        runCatching {
            bassBoost = BassBoost(0, 0).apply { enabled = true }
        }
    }

    private fun applyEqPreset(preset: EqPreset) {
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            if (bands <= 0) return
            val range = eq.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()
            val span = (max - min) / 2
            val gains = when (preset) {
                EqPreset.FLAT -> listOf(0f, 0f, 0f, 0f, 0f)
                EqPreset.BASS_BOOST -> listOf(0.85f, 0.5f, 0.0f, 0.15f, 0.25f)
                EqPreset.VOCAL -> listOf(-0.2f, 0.1f, 0.65f, 0.55f, 0.2f)
                EqPreset.NIGHT_DRIVE -> listOf(0.55f, 0.35f, -0.1f, 0.35f, 0.5f)
                EqPreset.KUTHU -> listOf(0.95f, 0.6f, 0.15f, 0.5f, 0.7f)
            }
            for (i in 0 until bands) {
                val factor = gains.getOrElse(i) { 0f }
                val level = (factor * span).toInt().coerceIn(min, max).toShort()
                eq.setBandLevel(i.toShort(), level)
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    val strength: Short = when (preset) {
                        EqPreset.BASS_BOOST -> 700
                        EqPreset.KUTHU -> 850
                        EqPreset.NIGHT_DRIVE -> 450
                        else -> 0
                    }
                    bb.setStrength(strength)
                }
            }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { focusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                if (!PlaybackEngine.isPlaying) requestAudioFocus()
                PlaybackEngine.togglePlay(this)
            }
            ACTION_NEXT -> {
                requestAudioFocus()
                PlaybackEngine.nextTrack(this)
            }
            ACTION_PREV -> {
                requestAudioFocus()
                PlaybackEngine.prevTrack(this)
            }
            ACTION_STOP -> {
                resumeOnFocusGain = false
                PlaybackEngine.stopAll()
                stopForegroundService()
                return START_NOT_STICKY
            }
        }

        if (PlaybackEngine.isPlaying) requestAudioFocus()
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
        PlaybackEngine.setProgressSyncListener(null)
        PlaybackEngine.setEqPresetAppliedListener(null)
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyReceiverRegistered = false
        }
        abandonAudioFocus()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        serviceScope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        mediaSession?.release()
        super.onDestroy()
    }

    private fun stopForegroundService() {
        abandonAudioFocus()
        wakeLock?.let { if (it.isHeld) it.release() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun resolveDurationMs(track: Track?): Long {
        if (PlaybackEngine.duration > 0f) {
            return (PlaybackEngine.duration * 1000f).toLong()
        }
        val raw = track?.duration?.trim() ?: return 0L
        if (raw.equals("LIVE", ignoreCase = true) || raw.equals("YT", ignoreCase = true)) return 0L
        val parts = raw.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            else -> 0L
        }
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

    private fun syncMediaSessionProgress() {
        val track = PlaybackEngine.currentTrack
        val durationMs = resolveDurationMs(track)
        val positionMs = (PlaybackEngine.currentTime * 1000f).toLong().coerceAtLeast(0L)
        val stateCode = when {
            PlaybackEngine.isBuffering -> PlaybackStateCompat.STATE_BUFFERING
            PlaybackEngine.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            else -> PlaybackStateCompat.STATE_PAUSED
        }

        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_SEEK_TO or
                        PlaybackStateCompat.ACTION_STOP
                )
                .setState(
                    stateCode,
                    positionMs,
                    if (PlaybackEngine.isPlaying) PlaybackEngine.playbackRate else 0f
                )
                .build()
        )

        if (track != null && (lastSyncedMetaVideoId != track.videoId || lastSyncedDurationMs != durationMs)) {
            updateMetadataOnly(track, durationMs)
        }
    }

    private fun updateMetadataOnly(track: Track?, durationMs: Long) {
        val artwork = if (track != null && cachedArtVideoId == track.videoId) cachedArtBitmap else null
        lastSyncedMetaVideoId = track?.videoId
        lastSyncedDurationMs = durationMs

        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track?.title ?: "Auromax")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track?.artist ?: "YouTube Audio")
        if (durationMs > 0L) {
            metaBuilder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
        }
        if (artwork != null) {
            metaBuilder
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, artwork)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, artwork)
        }
        mediaSession?.setMetadata(metaBuilder.build())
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
        val durationMs = resolveDurationMs(track)

        syncMediaSessionProgress()
        updateMetadataOnly(track, durationMs)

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
            .setContentTitle(track?.title ?: "Auromax")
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
                "Auromax Audio Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background playback controls for Auromax"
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
