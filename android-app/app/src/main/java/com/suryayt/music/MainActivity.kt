package com.suryayt.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = CyanSignal,
                    secondary = VermilionGlow,
                    background = ObsidianBg,
                    surface = PanelSurface,
                    onBackground = TextBone,
                    onSurface = TextBone
                )
            ) {
                SuryaYTApp()
            }
        }
    }
}

@Composable
fun SuryaYTApp() {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    val scope = rememberCoroutineScope()

    var showBoot by remember { mutableStateOf(!PlaybackEngine.isPlaying) }
    LaunchedEffect(Unit) {
        PlaybackEngine.streamQuality = store.loadQuality()
        if (showBoot) {
            delay(1100)
            showBoot = false
        }
    }

    var activeTab by remember { mutableStateOf(AppTab.DISCOVER) }
    var selectedMood by remember { mutableStateOf("All") }
    var featuredStation by remember { mutableStateOf(CURATED_STATIONS.first()) }

    val queue = PlaybackEngine.queue
    val queueIndex = PlaybackEngine.queueIndex
    val currentTrack = PlaybackEngine.currentTrack
    val isPlaying = PlaybackEngine.isPlaying
    val isBuffering = PlaybackEngine.isBuffering
    val currentTime = PlaybackEngine.currentTime
    val duration = PlaybackEngine.duration
    val shuffle = PlaybackEngine.shuffle
    val repeatMode = PlaybackEngine.repeatMode
    val playbackRate = PlaybackEngine.playbackRate
    val streamQuality = PlaybackEngine.streamQuality
    val playerError = PlaybackEngine.playerError

    var playerExpanded by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var jukeboxMode by remember { mutableStateOf(store.loadJukeboxMode()) }

    var likedTracks by remember { mutableStateOf(store.loadLikedTracks()) }
    var playlists by remember { mutableStateOf(store.loadPlaylists()) }
    var recentlyPlayed by remember { mutableStateOf(store.loadRecentlyPlayed()) }
    var freshTamilSongs by remember { mutableStateOf(CURATED_STATIONS.first().tracks) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var playlistDialogTrack by remember { mutableStateOf<Track?>(null) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showSpotifyDialog by remember { mutableStateOf(false) }
    var spotifyImporting by remember { mutableStateOf(false) }
    var spotifyImportError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        SuryaApi.fetchTamilFresh().onSuccess { list ->
            if (list.isNotEmpty()) freshTamilSongs = list
        }
    }

    LaunchedEffect(currentTrack?.videoId, isPlaying) {
        val track = currentTrack
        if (track != null && isPlaying) {
            recentlyPlayed = store.recordRecentlyPlayed(track)
        }
    }

    val likedIds = remember(likedTracks) { likedTracks.map { it.videoId }.toSet() }

    fun toggleLike(track: Track) {
        val next = if (likedIds.contains(track.videoId)) {
            likedTracks.filterNot { it.videoId == track.videoId }
        } else {
            listOf(track) + likedTracks
        }
        likedTracks = next
        store.saveLikedTracks(next)
    }

    fun runSearch(q: String, overrideJukebox: Boolean? = null) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        val allowJukebox = overrideJukebox ?: jukeboxMode
        activeTab = AppTab.SEARCH
        searching = true
        searchError = null
        scope.launch {
            SuryaApi.searchYouTube(trimmed, allowJukebox)
                .onSuccess { searchResults = it }
                .onFailure { searchError = it.message ?: "Search failed" }
            searching = false
        }
    }

    fun importSpotifyPlaylist(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        spotifyImporting = true
        spotifyImportError = null
        scope.launch {
            SuryaApi.importSpotifyPlaylist(trimmed)
                .onSuccess { (title, tracks) ->
                    if (tracks.isEmpty()) {
                        spotifyImportError = "No playable tracks matched from this playlist."
                    } else {
                        val imported = Playlist(
                            id = UUID.randomUUID().toString(),
                            title = title,
                            tracks = tracks
                        )
                        val next = listOf(imported) + playlists
                        playlists = next
                        store.savePlaylists(next)
                        selectedPlaylistId = imported.id
                        activeTab = AppTab.LIBRARY
                        showSpotifyDialog = false
                    }
                }
                .onFailure { spotifyImportError = it.message ?: "Spotify import failed" }
            spotifyImporting = false
        }
    }

    BackHandler(enabled = playerExpanded || selectedPlaylistId != null) {
        when {
            playerExpanded -> playerExpanded = false
            selectedPlaylistId != null -> selectedPlaylistId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        CyberWaveBackground(isPlaying = isPlaying)

        // Persistent audio WebView reparented into this container; survives minimize & background playback
        Box(
            modifier = Modifier
                .size(2.dp)
                .alpha(0.01f)
        ) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).also { frame ->
                        PlaybackEngine.attachToContainer(frame, ctx.applicationContext)
                    }
                },
                update = { frame ->
                    PlaybackEngine.attachToContainer(frame, frame.context.applicationContext)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopTelemetryHeader(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onOpenWeb = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://surya-yt-music.cloud.run"))
                        )
                    }
                )
            },
            bottomBar = {
                Column(modifier = Modifier.background(PanelSurface.copy(alpha = 0.96f))) {
                    currentTrack?.let { track ->
                        MiniPlayerDock(
                            track = track,
                            isPlaying = isPlaying,
                            progress = if (duration > 0f) (currentTime / duration).coerceIn(0f, 1f) else 0f,
                            onExpand = { playerExpanded = true },
                            onTogglePlay = { PlaybackEngine.togglePlay(context) },
                            onNext = { PlaybackEngine.nextTrack(context) }
                        )
                    }
                    NavigationBar(
                        containerColor = PanelSurface,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val icon = when (tab) {
                                AppTab.DISCOVER -> Icons.Rounded.Explore
                                AppTab.SEARCH -> Icons.Rounded.Search
                                AppTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                AppTab.QUEUE -> Icons.Rounded.QueueMusic
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    if (tab != AppTab.LIBRARY) selectedPlaylistId = null
                                },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanSignal,
                                    selectedTextColor = CyanSignal,
                                    indicatorColor = CyanSignal.copy(alpha = 0.14f),
                                    unselectedIconColor = TextSlate,
                                    unselectedTextColor = TextSlate
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = activeTab,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                label = "tabTransition"
            ) { tab ->
                when (tab) {
                    AppTab.DISCOVER -> DiscoverScreen(
                        selectedMood = selectedMood,
                        onSelectMood = { selectedMood = it },
                        featuredStation = featuredStation,
                        onSelectStation = { featuredStation = it },
                        freshTamilSongs = freshTamilSongs,
                        recentlyPlayed = recentlyPlayed,
                        playlists = playlists,
                        likedTracks = likedTracks,
                        onOpenPlaylist = { plId ->
                            selectedPlaylistId = plId
                            activeTab = AppTab.LIBRARY
                        },
                        onPlayPlaylist = { pl ->
                            if (pl.tracks.isNotEmpty()) {
                                PlaybackEngine.playTrackNow(context, pl.tracks.first(), pl.tracks)
                            }
                        },
                        onCreatePlaylist = {
                            playlistDialogTrack = null
                            showPlaylistDialog = true
                        },
                        onImportSpotify = {
                            spotifyImportError = null
                            showSpotifyDialog = true
                        },
                        onPlayStation = { st, shuf ->
                            PlaybackEngine.shuffle = shuf
                            val list = if (shuf) st.tracks.shuffled() else st.tracks
                            if (list.isNotEmpty()) PlaybackEngine.playTrackNow(context, list.first(), list)
                        },
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        likedIds = likedIds,
                        onPlayTrack = { t, list -> PlaybackEngine.playTrackNow(context, t, list) },
                        onToggleLike = ::toggleLike,
                        onAddPlaylist = { t ->
                            playlistDialogTrack = t
                            showPlaylistDialog = true
                        },
                        onQueueTrack = { t -> PlaybackEngine.queue = PlaybackEngine.queue + t }
                    )

                    AppTab.SEARCH -> SearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onSubmitSearch = { runSearch(searchQuery) },
                        jukeboxMode = jukeboxMode,
                        onToggleJukeboxMode = { enabled ->
                            jukeboxMode = enabled
                            store.saveJukeboxMode(enabled)
                            if (searchQuery.isNotBlank()) {
                                runSearch(searchQuery, enabled)
                            }
                        },
                        results = searchResults,
                        searching = searching,
                        error = searchError,
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        likedIds = likedIds,
                        onPlayTrack = { t -> PlaybackEngine.playTrackNow(context, t, searchResults) },
                        onToggleLike = ::toggleLike,
                        onAddPlaylist = { t ->
                            playlistDialogTrack = t
                            showPlaylistDialog = true
                        },
                        onQueueTrack = { t -> PlaybackEngine.queue = PlaybackEngine.queue + t }
                    )

                    AppTab.LIBRARY -> LibraryScreen(
                        likedTracks = likedTracks,
                        playlists = playlists,
                        recentlyPlayed = recentlyPlayed,
                        onClearHistory = {
                            store.clearRecentlyPlayed()
                            recentlyPlayed = emptyList()
                        },
                        selectedPlaylistId = selectedPlaylistId,
                        onSelectPlaylist = { selectedPlaylistId = it },
                        onCreateNewPlaylist = {
                            playlistDialogTrack = null
                            showPlaylistDialog = true
                        },
                        onImportSpotify = {
                            spotifyImportError = null
                            showSpotifyDialog = true
                        },
                        onDeletePlaylist = { id ->
                            val next = playlists.filterNot { it.id == id }
                            playlists = next
                            store.savePlaylists(next)
                            if (selectedPlaylistId == id) selectedPlaylistId = null
                        },
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        likedIds = likedIds,
                        onPlayTrack = { t, list -> PlaybackEngine.playTrackNow(context, t, list) },
                        onToggleLike = ::toggleLike,
                        onAddPlaylist = { t ->
                            playlistDialogTrack = t
                            showPlaylistDialog = true
                        },
                        onQueueTrack = { t -> PlaybackEngine.queue = PlaybackEngine.queue + t }
                    )

                    AppTab.QUEUE -> QueueScreen(
                        queue = queue,
                        queueIndex = queueIndex,
                        onJumpTo = { idx -> PlaybackEngine.jumpToIndex(context, idx) },
                        onRemoveAt = { idx ->
                            PlaybackEngine.queue = queue.filterIndexed { i, _ -> i != idx }
                            if (idx < queueIndex) {
                                PlaybackEngine.queueIndex = (queueIndex - 1).coerceAtLeast(0)
                            }
                        },
                        onClear = {
                            PlaybackEngine.queue = emptyList()
                            PlaybackEngine.queueIndex = 0
                            PlaybackEngine.stopAll()
                        }
                    )
                }
            }
        }

        // Fullscreen Animated Now Playing Deck
        AnimatedVisibility(
            visible = playerExpanded && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            currentTrack?.let { track ->
                FullTelemetryPlayer(
                    track = track,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    currentTime = currentTime,
                    duration = duration,
                    shuffle = shuffle,
                    repeatMode = repeatMode,
                    playbackRate = playbackRate,
                    streamQuality = streamQuality,
                    isLiked = likedIds.contains(track.videoId),
                    errorText = playerError,
                    onClose = { playerExpanded = false },
                    onTogglePlay = { PlaybackEngine.togglePlay(context) },
                    onPrev = { PlaybackEngine.prevTrack(context) },
                    onNext = { PlaybackEngine.nextTrack(context) },
                    onSeek = { sec -> PlaybackEngine.seekTo(sec) },
                    onToggleShuffle = { PlaybackEngine.shuffle = !PlaybackEngine.shuffle },
                    onCycleRepeat = {
                        PlaybackEngine.repeatMode = when (PlaybackEngine.repeatMode) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                    },
                    onSelectRate = { r -> PlaybackEngine.setRate(r) },
                    onSelectQuality = { q ->
                        PlaybackEngine.setQuality(q)
                        store.saveQuality(q)
                    },
                    onToggleLike = { toggleLike(track) },
                    onAddPlaylist = {
                        playlistDialogTrack = track
                        showPlaylistDialog = true
                    }
                )
            }
        }

        if (showPlaylistDialog) {
            PlaylistDialog(
                track = playlistDialogTrack,
                playlists = playlists,
                onDismiss = { showPlaylistDialog = false },
                onCreate = { title ->
                    val created = Playlist(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        tracks = listOfNotNull(playlistDialogTrack)
                    )
                    val next = listOf(created) + playlists
                    playlists = next
                    store.savePlaylists(next)
                    showPlaylistDialog = false
                },
                onAddToExisting = { plId ->
                    val target = playlistDialogTrack ?: return@PlaylistDialog
                    val next = playlists.map { pl ->
                        if (pl.id == plId && pl.tracks.none { it.videoId == target.videoId }) {
                            pl.copy(tracks = pl.tracks + target)
                        } else pl
                    }
                    playlists = next
                    store.savePlaylists(next)
                    showPlaylistDialog = false
                }
            )
        }

        if (showSpotifyDialog) {
            SpotifyImportDialog(
                importing = spotifyImporting,
                errorText = spotifyImportError,
                onDismiss = {
                    if (!spotifyImporting) showSpotifyDialog = false
                },
                onImport = { url -> importSpotifyPlaylist(url) }
            )
        }

        BootSplashOverlay(visible = showBoot)
    }
}

@Composable
private fun TopTelemetryHeader(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onOpenWeb: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Auromax",
            color = TextBone,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulsingStatusChip(isPlaying = isPlaying, isBuffering = isBuffering)
            IconButton(
                onClick = onOpenWeb,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GlassElevated)
                    .border(1.dp, HairlineGlow, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.OpenInNew,
                    contentDescription = "Open Web Studio",
                    tint = TextBone,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private const val LIKED_PLAYLIST_ID = "__liked_songs__"

@Composable
private fun DiscoverScreen(
    selectedMood: String,
    onSelectMood: (String) -> Unit,
    featuredStation: Station,
    onSelectStation: (Station) -> Unit,
    freshTamilSongs: List<Track>,
    recentlyPlayed: List<Track>,
    playlists: List<Playlist>,
    likedTracks: List<Track>,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportSpotify: () -> Unit,
    onPlayStation: (Station, Boolean) -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onQueueTrack: (Track) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(CURATED_STATIONS, key = { "hero_${it.id}" }) { st ->
                    val isSelected = st.id == featuredStation.id
                    Box(
                        modifier = Modifier
                            .width(308.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(GlassElevated, PanelSurface)
                                )
                            )
                            .border(
                                1.5.dp,
                                if (isSelected) CyanSignal.copy(alpha = 0.7f) else Color(0x22FFFFFF),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectStation(st) }
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = st.tracks.firstOrNull()?.thumbnail,
                                    contentDescription = st.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TAMIL SINGLES // ${st.mood.uppercase()}",
                                        color = VermilionGlow,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = st.name,
                                        color = TextBone,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = st.tagline,
                                        color = TextSlate,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onSelectStation(st)
                                        onPlayStation(st, false)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanSignal,
                                        contentColor = ObsidianBg
                                    ),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play Songs", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSelectStation(st)
                                        onPlayStation(st, true)
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Shuffle", color = TextBone, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (recentlyPlayed.isNotEmpty()) {
            item {
                Text(
                    text = "RECENTLY PLAYED TAMIL SONGS // ${recentlyPlayed.size}",
                    color = CyanSignal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentlyPlayed.take(10), key = { "recent_${it.videoId}" }) { track ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PanelSurface)
                                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(12.dp))
                                .clickable { onPlayTrack(track, recentlyPlayed) }
                                .padding(8.dp)
                        ) {
                            AsyncImage(
                                model = track.thumbnail,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = track.title,
                                color = TextBone,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                color = TextSlate,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            val likedPlaylist = remember(likedTracks) {
                Playlist(LIKED_PLAYLIST_ID, "Liked Songs", likedTracks)
            }
            val homePlaylists = remember(likedPlaylist, playlists) {
                listOf(likedPlaylist) + playlists
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YOUR PLAYLISTS // ${homePlaylists.size}",
                        color = CyanSignal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "+ SPOTIFY",
                            color = VermilionGlow,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onImportSpotify() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "+ NEW",
                            color = CyanSignal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCreatePlaylist() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(homePlaylists, key = { "home_pl_${it.id}" }) { pl ->
                        val isLikedPl = pl.id == LIKED_PLAYLIST_ID
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PanelSurface)
                                .border(
                                    1.dp,
                                    if (isLikedPl) VermilionGlow.copy(alpha = 0.45f) else Color(0x1AFFFFFF),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onOpenPlaylist(pl.id) }
                                .padding(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isLikedPl) {
                                            Brush.linearGradient(
                                                listOf(
                                                    VermilionGlow.copy(alpha = 0.35f),
                                                    CyanSignal.copy(alpha = 0.22f)
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(GlassElevated, PanelSurface)
                                            )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                val thumb = pl.tracks.firstOrNull()?.thumbnail
                                if (!thumb.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = pl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isLikedPl) Icons.Rounded.Favorite else Icons.Rounded.QueueMusic,
                                        contentDescription = pl.title,
                                        tint = if (isLikedPl) VermilionGlow else CyanSignal,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                if (isLikedPl) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianBg.copy(alpha = 0.78f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            tint = VermilionGlow,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                if (pl.tracks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(CyanSignal)
                                            .clickable { onPlayPlaylist(pl) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${pl.title}",
                                            tint = ObsidianBg,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = pl.title,
                                color = TextBone,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pl.tracks.size} ${if (pl.tracks.size == 1) "song" else "songs"}",
                                color = if (isLikedPl) VermilionGlow else TextSlate,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "NEWLY RELEASED TAMIL SONGS // SINGLES ONLY",
                color = VermilionGlow,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        itemsIndexed(freshTamilSongs.take(8), key = { _, t -> "fresh_${t.videoId}" }) { idx, track ->
            TrackListItem(
                track = track,
                index = idx,
                isCurrent = currentTrack?.videoId == track.videoId,
                isPlaying = isPlaying,
                isLiked = likedIds.contains(track.videoId),
                onPlay = { onPlayTrack(track, freshTamilSongs) },
                onToggleLike = { onToggleLike(track) },
                onAddPlaylist = { onAddPlaylist(track) },
                onQueue = { onQueueTrack(track) }
            )
        }
    }
}

@Composable
private fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    jukeboxMode: Boolean,
    onToggleJukeboxMode: (Boolean) -> Unit,
    results: List<Track>,
    searching: Boolean,
    error: String?,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onPlayTrack: (Track) -> Unit,
    onToggleLike: (Track) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onQueueTrack: (Track) -> Unit
) {
    val suggestions = listOf("Sai Abhyankkar", "Anirudh Tamil", "AR Rahman Tamil", "Yuvan Hits")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (jukeboxMode) "Search Tamil songs, jukeboxes, artists..."
                        else "Search single Tamil songs & artists..."
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                trailingIcon = {
                    IconButton(onClick = onSubmitSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = CyanSignal)
                    }
                },
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelSurface)
                    .border(
                        1.dp,
                        if (jukeboxMode) VermilionGlow.copy(alpha = 0.5f) else CyanSignal.copy(alpha = 0.35f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (jukeboxMode) "JUKEBOX MODE: ON" else "SINGLE TRACKS ONLY",
                        color = if (jukeboxMode) VermilionGlow else CyanSignal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (jukeboxMode) "Includes jukeboxes & long albums" else "Hides jukeboxes & multi-hour mixes",
                        color = TextSlate,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = jukeboxMode,
                    onCheckedChange = onToggleJukeboxMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = VermilionGlow,
                        uncheckedThumbColor = CyanSignal,
                        uncheckedTrackColor = GlassElevated
                    )
                )
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { s ->
                    AssistChip(
                        onClick = {
                            onQueryChange(s)
                            onSubmitSearch()
                        },
                        label = { Text(s, fontSize = 12.sp) }
                    )
                }
            }
        }

        if (searching) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CyanSignal)
                }
            }
        }

        error?.let { msg ->
            item {
                Text(
                    text = msg,
                    color = VermilionGlow,
                    fontSize = 13.sp
                )
            }
        }

        itemsIndexed(results, key = { _, t -> t.videoId }) { idx, track ->
            TrackListItem(
                track = track,
                index = idx,
                isCurrent = currentTrack?.videoId == track.videoId,
                isPlaying = isPlaying,
                isLiked = likedIds.contains(track.videoId),
                onPlay = { onPlayTrack(track) },
                onToggleLike = { onToggleLike(track) },
                onAddPlaylist = { onAddPlaylist(track) },
                onQueue = { onQueueTrack(track) }
            )
        }
    }
}

@Composable
private fun LibraryScreen(
    likedTracks: List<Track>,
    playlists: List<Playlist>,
    recentlyPlayed: List<Track>,
    onClearHistory: () -> Unit,
    selectedPlaylistId: String?,
    onSelectPlaylist: (String?) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onImportSpotify: () -> Unit,
    onDeletePlaylist: (String) -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onQueueTrack: (Track) -> Unit
) {
    val likedPlaylist = remember(likedTracks) {
        Playlist(LIKED_PLAYLIST_ID, "Liked Songs", likedTracks)
    }
    val allPlaylists = remember(likedPlaylist, playlists) {
        listOf(likedPlaylist) + playlists
    }
    val activePl = allPlaylists.find { it.id == selectedPlaylistId }
    var librarySection by remember { mutableIntStateOf(0) } // 0 = Playlists (includes Liked), 1 = History

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = librarySection == 0 || activePl != null,
                        onClick = {
                            librarySection = 0
                            onSelectPlaylist(null)
                        },
                        label = { Text("Playlists (${allPlaylists.size})") }
                    )
                    FilterChip(
                        selected = librarySection == 1 && activePl == null,
                        onClick = {
                            librarySection = 1
                            onSelectPlaylist(null)
                        },
                        label = { Text("History (${recentlyPlayed.size})") }
                    )
                }
                IconButton(onClick = onImportSpotify) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = "Import Spotify", tint = VermilionGlow)
                }
                IconButton(onClick = onCreateNewPlaylist) {
                    Icon(Icons.Rounded.AddCircle, contentDescription = "New playlist", tint = CyanSignal)
                }
            }
        }

        if (activePl != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activePl.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextBone)
                        Text(
                            text = "${activePl.tracks.size} ${if (activePl.tracks.size == 1) "track" else "tracks"}" +
                                if (activePl.id == LIKED_PLAYLIST_ID) " • Liked Playlist" else "",
                            color = if (activePl.id == LIKED_PLAYLIST_ID) VermilionGlow else CyanSignal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activePl.tracks.isNotEmpty()) {
                            IconButton(onClick = { onPlayTrack(activePl.tracks.first(), activePl.tracks) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = CyanSignal)
                            }
                        }
                        TextButton(onClick = { onSelectPlaylist(null) }) {
                            Text("Back", color = CyanSignal)
                        }
                    }
                }
            }
            if (activePl.tracks.isEmpty()) {
                item {
                    Text(
                        text = if (activePl.id == LIKED_PLAYLIST_ID) {
                            "Tap the heart icon on any song to save it to your Liked Songs playlist."
                        } else {
                            "No songs in this playlist yet."
                        },
                        color = TextSlate,
                        fontSize = 13.sp
                    )
                }
            }
            itemsIndexed(activePl.tracks, key = { idx, t -> "${activePl.id}_${t.videoId}_$idx" }) { idx, t ->
                TrackListItem(
                    track = t,
                    index = idx,
                    isCurrent = currentTrack?.videoId == t.videoId,
                    isPlaying = isPlaying,
                    isLiked = likedIds.contains(t.videoId),
                    onPlay = { onPlayTrack(t, activePl.tracks) },
                    onToggleLike = { onToggleLike(t) },
                    onAddPlaylist = { onAddPlaylist(t) },
                    onQueue = { onQueueTrack(t) }
                )
            }
        } else if (librarySection == 0) {
            items(allPlaylists, key = { it.id }) { pl ->
                val isLikedPl = pl.id == LIKED_PLAYLIST_ID
                val thumb = pl.tracks.firstOrNull()?.thumbnail
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelSurface)
                        .border(
                            1.dp,
                            if (isLikedPl) VermilionGlow.copy(alpha = 0.45f) else Color(0x18FFFFFF),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectPlaylist(pl.id) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isLikedPl) {
                                    Brush.linearGradient(
                                        listOf(
                                            VermilionGlow.copy(alpha = 0.35f),
                                            CyanSignal.copy(alpha = 0.25f)
                                        )
                                    )
                                } else {
                                    Brush.linearGradient(listOf(GlassElevated, PanelSurface))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!thumb.isNullOrBlank()) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = pl.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = if (isLikedPl) Icons.Rounded.Favorite else Icons.Rounded.QueueMusic,
                                contentDescription = pl.title,
                                tint = if (isLikedPl) VermilionGlow else CyanSignal,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.title, color = TextBone, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            text = if (isLikedPl) "${pl.tracks.size} tracks • Liked Playlist" else "${pl.tracks.size} tracks",
                            color = if (isLikedPl) VermilionGlow else TextSlate,
                            fontSize = 12.sp
                        )
                    }
                    if (pl.tracks.isNotEmpty()) {
                        IconButton(onClick = { onPlayTrack(pl.tracks.first(), pl.tracks) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${pl.title}", tint = CyanSignal)
                        }
                    }
                    if (!isLikedPl) {
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = VermilionGlow)
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SONG PLAYED HISTORY // ${recentlyPlayed.size}",
                        color = CyanSignal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    if (recentlyPlayed.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = VermilionGlow, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (recentlyPlayed.isEmpty()) {
                item {
                    Text(
                        text = "Songs you play will appear here for quick replay.",
                        color = TextSlate,
                        fontSize = 13.sp
                    )
                }
            }
            itemsIndexed(recentlyPlayed, key = { _, t -> "hist_${t.videoId}" }) { idx, t ->
                TrackListItem(
                    track = t,
                    index = idx,
                    isCurrent = currentTrack?.videoId == t.videoId,
                    isPlaying = isPlaying,
                    isLiked = likedIds.contains(t.videoId),
                    onPlay = { onPlayTrack(t, recentlyPlayed) },
                    onToggleLike = { onToggleLike(t) },
                    onAddPlaylist = { onAddPlaylist(t) },
                    onQueue = { onQueueTrack(t) }
                )
            }
        }
    }
}

@Composable
private fun QueueScreen(
    queue: List<Track>,
    queueIndex: Int,
    onJumpTo: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClear: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ACTIVE QUEUE // ${queue.size}",
                    color = CyanSignal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
                if (queue.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text("Clear", color = VermilionGlow)
                    }
                }
            }
        }

        itemsIndexed(queue) { idx, track ->
            val active = idx == queueIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) CyanSignal.copy(alpha = 0.14f) else PanelSurface)
                    .border(
                        1.dp,
                        if (active) CyanSignal.copy(alpha = 0.6f) else Color(0x14FFFFFF),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onJumpTo(idx) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = track.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp, 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = if (active) CyanSignal else TextBone,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(track.artist, color = TextSlate, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = { onRemoveAt(idx) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = TextSlate, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TrackListItem(
    track: Track,
    index: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onAddPlaylist: () -> Unit,
    onQueue: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isCurrent) 1.01f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rowScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) CyanSignal.copy(alpha = 0.12f) else PanelSurface.copy(alpha = 0.86f))
            .border(
                1.dp,
                if (isCurrent) CyanSignal.copy(alpha = 0.55f) else Color(0x14FFFFFF),
                RoundedCornerShape(12.dp)
            )
            .clickable { onPlay() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isCurrent && isPlaying) "▶" else String.format("%02d", index + 1),
            color = if (isCurrent) CyanSignal else TextSlate,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
        AsyncImage(
            model = track.thumbnail,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp, 38.dp)
                .clip(RoundedCornerShape(7.dp))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent) CyanSignal else TextBone,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} • ${track.duration}",
                color = TextSlate,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleLike, modifier = Modifier.size(32.dp)) {
            Icon(
                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Like",
                tint = if (isLiked) VermilionGlow else TextSlate,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onQueue, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Rounded.PlaylistAdd,
                contentDescription = "Queue",
                tint = TextSlate,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onAddPlaylist, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Save to playlist",
                tint = TextSlate,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MiniPlayerDock(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onExpand() }
            .background(GlassElevated)
            .border(1.dp, HairlineGlow)
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = CyanSignal,
            trackColor = Color(0x22FFFFFF)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = TextBone,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track.artist,
                    color = CyanSignal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CyanSignal)
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = ObsidianBg
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextBone)
            }
        }
    }
}

@Composable
private fun FullTelemetryPlayer(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentTime: Float,
    duration: Float,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    playbackRate: Float,
    streamQuality: StreamQuality,
    isLiked: Boolean,
    errorText: String?,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectRate: (Float) -> Unit,
    onSelectQuality: (StreamQuality) -> Unit,
    onToggleLike: () -> Unit,
    onAddPlaylist: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0D16), ObsidianBg)
                )
            )
            .clickable(interactionSource = interactionSource, indication = null) { }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = TextBone)
            }
            PulsingStatusChip(isPlaying = isPlaying, isBuffering = isBuffering)
            Spacer(modifier = Modifier.size(48.dp))
        }

        OrbitalSpectrumDeck(
            thumbnailUrl = track.thumbnail,
            isPlaying = isPlaying,
            isBuffering = isBuffering
        )

        errorText?.let {
            Text(
                text = it,
                color = VermilionGlow,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VermilionGlow.copy(alpha = 0.14f))
                    .padding(10.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = TextBone,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist,
                        color = CyanSignal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) VermilionGlow else TextSlate
                    )
                }
                IconButton(onClick = onAddPlaylist) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Save", tint = TextBone)
                }
            }

            WaveformSeekBar(
                currentTime = currentTime,
                duration = duration,
                onSeek = onSeek
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    formatTimecode(currentTime),
                    color = TextSlate,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                Text(
                    if (duration > 0f) formatTimecode(duration) else track.duration,
                    color = TextSlate,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffle) CyanSignal else TextSlate
                    )
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Prev", tint = TextBone, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(CyanSignal, Color(0xFF00B8D4)))
                        )
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = ObsidianBg,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextBone, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != RepeatMode.OFF) CyanSignal else TextSlate
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { r ->
                    val selected = playbackRate == r
                    TextButton(onClick = { onSelectRate(r) }) {
                        Text(
                            "${r}x",
                            color = if (selected) CyanSignal else TextSlate,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelSurface.copy(alpha = 0.85f))
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUALITY",
                    color = TextSlate,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StreamQuality.entries.forEach { q ->
                        val active = q == streamQuality
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanSignal.copy(alpha = 0.18f) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (active) CyanSignal else Color(0x22FFFFFF),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectQuality(q) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = q.label,
                                color = if (active) CyanSignal else TextSlate,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDialog(
    track: Track?,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
    onAddToExisting: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text(if (track != null) "Save to Playlist" else "Create Playlist", color = TextBone) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (track != null && playlists.isNotEmpty()) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassElevated)
                                .clickable { onAddToExisting(pl.id) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pl.title, color = TextBone, fontWeight = FontWeight.Medium)
                            Text("${pl.tracks.size}", color = CyanSignal, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("New playlist name") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = ObsidianBg)
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSlate) }
        }
    )
}

@Composable
private fun SpotifyImportDialog(
    importing: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text("Import Spotify Playlist", color = TextBone) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a public Spotify playlist link. Tracks are automatically matched to single songs.",
                    color = TextSlate,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text("https://open.spotify.com/playlist/...") },
                    singleLine = true,
                    enabled = !importing
                )
                if (importing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanSignal, strokeWidth = 2.dp)
                        Text("Matching tracks...", color = CyanSignal, fontSize = 12.sp)
                    }
                }
                errorText?.let {
                    Text(it, color = VermilionGlow, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (url.isNotBlank()) onImport(url) },
                enabled = !importing && url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = ObsidianBg)
            ) {
                Text(if (importing) "Importing..." else "Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !importing) {
                Text("Cancel", color = TextSlate)
            }
        }
    )
}

private fun formatTimecode(seconds: Float): String {
    if (seconds <= 0f) return "0:00"
    val total = seconds.toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
