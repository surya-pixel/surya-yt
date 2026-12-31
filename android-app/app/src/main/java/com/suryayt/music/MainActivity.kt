package com.suryayt.music

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

private const val LIKED_PLAYLIST_ID = "__liked_songs__"

private data class BrowseCategory(
    val title: String,
    val query: String,
    val colorA: Color,
    val colorB: Color
)

private val SEARCH_CATEGORIES = listOf(
    BrowseCategory("Tamil 2025–26 Hits", "latest tamil hit song 2025 2026 official", Color(0xFF1DB954), Color(0xFF0E4D25)),
    BrowseCategory("Romantic Melodies", "tamil romantic melody love song official", Color(0xFFE1335A), Color(0xFF6B142C)),
    BrowseCategory("Mass & Kuthu", "tamil kuthu dance hit song official anirudh", Color(0xFFE86D1F), Color(0xFF6B2B08)),
    BrowseCategory("Anirudh Mix", "anirudh ravichander tamil hit song official", Color(0xFF2D6CE6), Color(0xFF122C66)),
    BrowseCategory("A.R. Rahman", "a r rahman tamil hit song official", Color(0xFF8D3BE8), Color(0xFF391463)),
    BrowseCategory("Yuvan Vibes", "yuvan shankar raja tamil hit song", Color(0xFF0F9D96), Color(0xFF073E3B)),
    BrowseCategory("Sai Abhyankkar", "sai abhyankkar tamil song official", Color(0xFFC738A5), Color(0xFF521244)),
    BrowseCategory("Night Chill Tamil", "tamil soothing night melody song sid sriram", Color(0xFF4C6073), Color(0xFF1D2733))
)

private sealed interface DetailSelection {
    data class StationDetail(val stationId: String) : DetailSelection
    data class PlaylistDetail(val playlistId: String) : DetailSelection
    data class CustomMixDetail(val title: String, val subtitle: String, val tracks: List<Track>) : DetailSelection
}

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
                AuromaxApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuromaxApp() {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        PlaybackEngine.ensureStore(context)
        PlaybackEngine.streamQuality = store.loadQuality()
        PlaybackEngine.setEq(store.loadEqPreset())
    }

    var activeTab by remember { mutableStateOf(AppTab.DISCOVER) }
    var detailSelection by remember { mutableStateOf<DetailSelection?>(null) }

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
    val eqPreset = PlaybackEngine.eqPreset
    val activeContextTitle = PlaybackEngine.activeContextTitle
    val sleepRemainingSec = PlaybackEngine.sleepRemainingSec
    val sleepEndOfTrack = PlaybackEngine.sleepEndOfTrack
    val playerError = PlaybackEngine.playerError

    var playerExpanded by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var jukeboxMode by remember { mutableStateOf(store.loadJukeboxMode()) }
    var searchHistory by remember { mutableStateOf(store.loadSearchHistory()) }
    var lastSearchedKey by remember { mutableStateOf("") }

    var likedTracks by remember { mutableStateOf(store.loadLikedTracks()) }
    var playlists by remember { mutableStateOf(store.loadPlaylists()) }
    var recentlyPlayed by remember { mutableStateOf(store.loadRecentlyPlayed()) }
    var stationExtras by remember { mutableStateOf(store.loadStationExtras()) }

    val liveStations = remember(stationExtras) {
        CURATED_STATIONS.map { st ->
            val extras = stationExtras[st.id].orEmpty()
            if (extras.isEmpty()) st
            else {
                val baseIds = st.tracks.map { it.videoId }.toHashSet()
                val uniqExtras = extras.filterNot { baseIds.contains(it.videoId) }
                st.copy(tracks = st.tracks + uniqExtras)
            }
        }
    }

    var freshTamilSongs by remember { mutableStateOf(CURATED_STATIONS.first().tracks) }
    var playlistDialogTrack by remember { mutableStateOf<Track?>(null) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showSpotifyDialog by remember { mutableStateOf(false) }
    var spotifyImporting by remember { mutableStateOf(false) }
    var spotifyImportError by remember { mutableStateOf<String?>(null) }
    var showQueueEditorSheet by remember { mutableStateOf(false) }
    var showAddToQueueDialog by remember { mutableStateOf(false) }
    var addSongsTargetPlaylistId by remember { mutableStateOf<String?>(null) }

    var optionsSheetTrack by remember { mutableStateOf<Track?>(null) }
    var optionsSheetPlaylistId by remember { mutableStateOf<String?>(null) }
    var renameTargetPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deleteTargetPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableIntStateOf(0) }

    fun showToast(msg: String) {
        toastMessage = msg
        toastSeq += 1
    }

    LaunchedEffect(toastSeq) {
        if (toastMessage != null) {
            delay(2300)
            toastMessage = null
        }
    }

    DisposableEffect(Unit) {
        PlaybackEngine.setStationExpandedListener { stId, fresh ->
            stationExtras = store.appendStationExtras(stId, fresh)
        }
        PlaybackEngine.setTrackRecordedListener { updated ->
            recentlyPlayed = updated
        }
        PlaybackEngine.setNoticeListener { msg ->
            showToast(msg)
        }
        onDispose {
            PlaybackEngine.setStationExpandedListener(null)
            PlaybackEngine.setTrackRecordedListener(null)
            PlaybackEngine.setNoticeListener(null)
        }
    }

    LaunchedEffect(Unit) {
        SuryaApi.fetchTamilFresh().onSuccess { list ->
            if (list.isNotEmpty()) freshTamilSongs = list
        }
    }

    val likedIds = remember(likedTracks) { likedTracks.map { it.videoId }.toSet() }

    fun toggleLike(track: Track) {
        val wasLiked = likedIds.contains(track.videoId)
        val next = if (wasLiked) {
            likedTracks.filterNot { it.videoId == track.videoId }
        } else {
            listOf(track) + likedTracks
        }
        likedTracks = next
        store.saveLikedTracks(next)
        showToast(if (wasLiked) "Removed from Liked Songs" else "Added to Liked Songs")
    }

    fun addTrackToQueue(track: Track) {
        PlaybackEngine.enqueue(context, track)
        showToast("Added to Queue")
    }

    fun playTrackNext(track: Track) {
        PlaybackEngine.enqueueNext(context, track)
        showToast("Playing next")
    }

    fun startSongRadio(track: Track) {
        showToast("Starting Song Radio...")
        scope.launch {
            val cleanTitle = track.title.replace(Regex("""\([^)]*\)|\[[^\]]*\]|\|.*"""), " ").trim()
            val q = "${track.artist} $cleanTitle tamil song"
            SuryaApi.searchYouTube(q, allowJukebox = false)
                .onSuccess { fetched ->
                    val radio = (listOf(track) + fetched.filterNot { it.videoId == track.videoId }).take(20)
                    PlaybackEngine.playTrackNow(
                        context = context,
                        track = track,
                        newQueue = radio,
                        contextTitle = "Radio: $cleanTitle"
                    )
                    showToast("Started Radio (${radio.size} songs)")
                }
                .onFailure {
                    PlaybackEngine.playTrackNow(context, track)
                }
        }
    }

    fun shareTrack(track: Track) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Listen to ${track.title} by ${track.artist} on Auromax:\nhttps://youtu.be/${track.videoId}"
            )
        }
        context.startActivity(Intent.createChooser(intent, "Share song"))
    }

    var searchGeneration by remember { mutableIntStateOf(0) }

    fun runSearch(q: String, overrideJukebox: Boolean? = null, saveHistory: Boolean = false) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) {
            searchResults = emptyList()
            searchError = null
            searching = false
            return
        }
        val allowJukebox = overrideJukebox ?: jukeboxMode
        lastSearchedKey = "${trimmed}__$allowJukebox"
        if (saveHistory) {
            searchHistory = store.addSearchHistory(trimmed)
        }
        val gen = ++searchGeneration
        searching = true
        searchError = null
        scope.launch {
            SuryaApi.searchYouTube(trimmed, allowJukebox)
                .onSuccess { if (gen == searchGeneration) searchResults = it }
                .onFailure { if (gen == searchGeneration) searchError = it.message ?: "Search failed" }
            if (gen == searchGeneration) searching = false
        }
    }

    LaunchedEffect(searchQuery, jukeboxMode, activeTab) {
        if (activeTab != AppTab.SEARCH) return@LaunchedEffect
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            searchResults = emptyList()
            searchError = null
            searching = false
            lastSearchedKey = ""
            return@LaunchedEffect
        }
        val key = "${trimmed}__$jukeboxMode"
        if (key == lastSearchedKey) return@LaunchedEffect
        delay(380)
        runSearch(trimmed, jukeboxMode, saveHistory = false)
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
                        activeTab = AppTab.LIBRARY
                        detailSelection = DetailSelection.PlaylistDetail(imported.id)
                        showSpotifyDialog = false
                        showToast("Imported \"$title\" (${tracks.size} songs)")
                    }
                }
                .onFailure { spotifyImportError = it.message ?: "Spotify import failed" }
            spotifyImporting = false
        }
    }

    val dailyMix = remember(recentlyPlayed, likedTracks, liveStations) {
        val combined = (likedTracks + recentlyPlayed + liveStations.flatMap { it.tracks.take(6) })
            .distinctBy { it.videoId }
            .take(20)
        combined
    }
    val onRepeatMix = remember(recentlyPlayed, liveStations) {
        val source = if (recentlyPlayed.size >= 4) recentlyPlayed else liveStations[1].tracks
        source.take(20)
    }

    val miniTint by rememberDominantColor(currentTrack?.thumbnail, fallback = Color(0xFF282828))

    BackHandler(
        enabled = showLyricsSheet || showAddToQueueDialog || showQueueEditorSheet ||
            playerExpanded || detailSelection != null
    ) {
        when {
            showLyricsSheet -> showLyricsSheet = false
            showAddToQueueDialog -> {
                showAddToQueueDialog = false
                addSongsTargetPlaylistId = null
            }
            showQueueEditorSheet -> showQueueEditorSheet = false
            playerExpanded -> playerExpanded = false
            detailSelection != null -> detailSelection = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Persistent off-screen WebView (>=200px for YouTube embed policy) isolated from rapid timer recompositions
        PersistentWebViewHost()

        Scaffold(
            containerColor = ObsidianBg,
            bottomBar = {
                Column(modifier = Modifier.background(Color(0xF5121212))) {
                    AnimatedVisibility(
                        visible = toastMessage != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        toastMessage?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF2E2E2E))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = msg,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    currentTrack?.let { track ->
                        MiniPlayerDock(
                            track = track,
                            isPlaying = isPlaying,
                            isLiked = likedIds.contains(track.videoId),
                            dominantTint = miniTint,
                            progress = if (duration > 0f) (currentTime / duration).coerceIn(0f, 1f) else 0f,
                            onExpand = { playerExpanded = true },
                            onTogglePlay = { PlaybackEngine.togglePlay(context) },
                            onToggleLike = { toggleLike(track) },
                            onNext = { PlaybackEngine.nextTrack(context) },
                            onPrev = { PlaybackEngine.prevTrack(context) }
                        )
                    }

                    NavigationBar(
                        containerColor = Color(0xFF121212),
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab && detailSelection == null
                            val icon = when (tab) {
                                AppTab.DISCOVER -> if (selected) Icons.Rounded.Home else Icons.Rounded.Home
                                AppTab.SEARCH -> Icons.Rounded.Search
                                AppTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                AppTab.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    detailSelection = null
                                    activeTab = tab
                                },
                                icon = {
                                    Icon(
                                        icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color.White else TextSlate
                                    )
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) Color.White else TextSlate
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val activeDetail = detailSelection
                if (activeDetail != null) {
                    val likedPlaylist = remember(likedTracks) {
                        Playlist(LIKED_PLAYLIST_ID, "Liked Songs", likedTracks)
                    }
                    val detailData: PlaylistDetailData? = when (activeDetail) {
                        is DetailSelection.StationDetail -> {
                            liveStations.find { it.id == activeDetail.stationId }?.let { st ->
                                PlaylistDetailData(
                                    id = st.id,
                                    title = st.name,
                                    subtitle = st.tagline,
                                    tracks = st.tracks,
                                    isStation = true,
                                    station = st,
                                    isCustomPlaylist = false,
                                    isLikedPlaylist = false
                                )
                            }
                        }
                        is DetailSelection.PlaylistDetail -> {
                            if (activeDetail.playlistId == LIKED_PLAYLIST_ID) {
                                PlaylistDetailData(
                                    id = LIKED_PLAYLIST_ID,
                                    title = "Liked Songs",
                                    subtitle = "Songs you liked",
                                    tracks = likedPlaylist.tracks,
                                    isStation = false,
                                    station = null,
                                    isCustomPlaylist = false,
                                    isLikedPlaylist = true
                                )
                            } else {
                                playlists.find { it.id == activeDetail.playlistId }?.let { pl ->
                                    PlaylistDetailData(
                                        id = pl.id,
                                        title = pl.title,
                                        subtitle = "Your playlist",
                                        tracks = pl.tracks,
                                        isStation = false,
                                        station = null,
                                        isCustomPlaylist = true,
                                        isLikedPlaylist = false
                                    )
                                }
                            }
                        }
                        is DetailSelection.CustomMixDetail -> {
                            PlaylistDetailData(
                                id = "mix_${activeDetail.title}",
                                title = activeDetail.title,
                                subtitle = activeDetail.subtitle,
                                tracks = activeDetail.tracks,
                                isStation = false,
                                station = null,
                                isCustomPlaylist = false,
                                isLikedPlaylist = false
                            )
                        }
                    }

                    if (detailData != null) {
                        PlaylistDetailView(
                            data = detailData,
                            currentTrack = currentTrack,
                            isPlaying = isPlaying,
                            likedIds = likedIds,
                            onBack = { detailSelection = null },
                            onPlayAll = { shuffled ->
                                if (detailData.station != null) {
                                    PlaybackEngine.playStation(context, detailData.station, shuffled)
                                } else if (detailData.tracks.isNotEmpty()) {
                                    PlaybackEngine.shuffle = shuffled
                                    val list = if (shuffled) detailData.tracks.shuffled() else detailData.tracks
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = list.first(),
                                        newQueue = list,
                                        contextTitle = detailData.title
                                    )
                                }
                            },
                            onPlayTrack = { track ->
                                if (detailData.station != null) {
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = track,
                                        newQueue = detailData.tracks,
                                        stationId = detailData.station.id,
                                        stationMood = detailData.station.mood,
                                        contextTitle = detailData.station.name
                                    )
                                } else {
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = track,
                                        newQueue = detailData.tracks,
                                        contextTitle = detailData.title
                                    )
                                }
                            },
                            onToggleLike = ::toggleLike,
                            onQuickQueue = ::addTrackToQueue,
                            onMoreClick = { t ->
                                optionsSheetTrack = t
                                optionsSheetPlaylistId = if (detailData.isCustomPlaylist) detailData.id else null
                            },
                            onAddSongsToPlaylist = if (detailData.isCustomPlaylist) {
                                {
                                    addSongsTargetPlaylistId = detailData.id
                                    showAddToQueueDialog = true
                                }
                            } else null,
                            onSaveCopy = if (!detailData.isCustomPlaylist && !detailData.isLikedPlaylist && detailData.tracks.isNotEmpty()) {
                                {
                                    val copy = Playlist(
                                        id = UUID.randomUUID().toString(),
                                        title = detailData.title,
                                        tracks = detailData.tracks
                                    )
                                    val next = listOf(copy) + playlists
                                    playlists = next
                                    store.savePlaylists(next)
                                    showToast("Saved \"${detailData.title}\" to Library")
                                }
                            } else null,
                            onRename = if (detailData.isCustomPlaylist) {
                                { playlists.find { it.id == detailData.id }?.let { renameTargetPlaylist = it } }
                            } else null,
                            onDelete = if (detailData.isCustomPlaylist) {
                                { playlists.find { it.id == detailData.id }?.let { deleteTargetPlaylist = it } }
                            } else null
                        )
                    } else {
                        detailSelection = null
                    }
                } else {
                    AnimatedContent(
                        targetState = activeTab,
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            AppTab.DISCOVER -> DiscoverScreen(
                                stations = liveStations,
                                dailyMix = dailyMix,
                                onRepeatMix = onRepeatMix,
                                freshTamilSongs = freshTamilSongs,
                                recentlyPlayed = recentlyPlayed,
                                playlists = playlists,
                                likedTracks = likedTracks,
                                currentTrack = currentTrack,
                                isPlaying = isPlaying,
                                likedIds = likedIds,
                                onOpenStation = { st ->
                                    detailSelection = DetailSelection.StationDetail(st.id)
                                },
                                onPlayStation = { st, shuf ->
                                    PlaybackEngine.playStation(context, st, shuf)
                                },
                                onOpenPlaylist = { plId ->
                                    detailSelection = DetailSelection.PlaylistDetail(plId)
                                },
                                onPlayPlaylist = { pl ->
                                    if (pl.tracks.isNotEmpty()) {
                                        PlaybackEngine.playTrackNow(
                                            context = context,
                                            track = pl.tracks.first(),
                                            newQueue = pl.tracks,
                                            contextTitle = pl.title
                                        )
                                    }
                                },
                                onOpenMix = { title, sub, tracks ->
                                    detailSelection = DetailSelection.CustomMixDetail(title, sub, tracks)
                                },
                                onCreatePlaylist = {
                                    playlistDialogTrack = null
                                    showPlaylistDialog = true
                                },
                                onImportSpotify = {
                                    spotifyImportError = null
                                    showSpotifyDialog = true
                                },
                                onPlayTrack = { t, list, ctxTitle ->
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = t,
                                        newQueue = list,
                                        contextTitle = ctxTitle
                                    )
                                },
                                onToggleLike = ::toggleLike,
                                onQuickQueue = ::addTrackToQueue,
                                onMoreClick = { t ->
                                    optionsSheetTrack = t
                                    optionsSheetPlaylistId = null
                                }
                            )

                            AppTab.SEARCH -> SearchScreen(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                onSubmitSearch = {
                                    runSearch(searchQuery, saveHistory = true)
                                },
                                jukeboxMode = jukeboxMode,
                                onToggleJukeboxMode = { enabled ->
                                    jukeboxMode = enabled
                                    store.saveJukeboxMode(enabled)
                                    if (searchQuery.isNotBlank()) {
                                        runSearch(searchQuery, enabled, saveHistory = false)
                                    }
                                },
                                searchHistory = searchHistory,
                                onRemoveHistory = { item -> searchHistory = store.removeSearchHistory(item) },
                                onClearHistory = {
                                    store.clearSearchHistory()
                                    searchHistory = emptyList()
                                },
                                results = searchResults,
                                searching = searching,
                                error = searchError,
                                currentTrack = currentTrack,
                                isPlaying = isPlaying,
                                likedIds = likedIds,
                                onPlayTrack = { t ->
                                    searchHistory = store.addSearchHistory(searchQuery)
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = t,
                                        newQueue = searchResults,
                                        contextTitle = "Search results"
                                    )
                                },
                                onToggleLike = ::toggleLike,
                                onQuickQueue = ::addTrackToQueue,
                                onMoreClick = { t ->
                                    optionsSheetTrack = t
                                    optionsSheetPlaylistId = null
                                }
                            )

                            AppTab.LIBRARY -> LibraryScreen(
                                likedTracks = likedTracks,
                                playlists = playlists,
                                recentlyPlayed = recentlyPlayed,
                                onClearHistory = {
                                    store.clearRecentlyPlayed()
                                    recentlyPlayed = emptyList()
                                    showToast("Cleared listening history")
                                },
                                onOpenPlaylist = { plId ->
                                    detailSelection = DetailSelection.PlaylistDetail(plId)
                                },
                                onPlayPlaylist = { pl ->
                                    if (pl.tracks.isNotEmpty()) {
                                        PlaybackEngine.playTrackNow(
                                            context = context,
                                            track = pl.tracks.first(),
                                            newQueue = pl.tracks,
                                            contextTitle = pl.title
                                        )
                                    }
                                },
                                onCreateNewPlaylist = {
                                    playlistDialogTrack = null
                                    showPlaylistDialog = true
                                },
                                onImportSpotify = {
                                    spotifyImportError = null
                                    showSpotifyDialog = true
                                },
                                onRequestDeletePlaylist = { pl -> deleteTargetPlaylist = pl },
                                onOpenBackup = { showBackupDialog = true },
                                currentTrack = currentTrack,
                                isPlaying = isPlaying,
                                likedIds = likedIds,
                                onPlayTrack = { t, list ->
                                    PlaybackEngine.playTrackNow(
                                        context = context,
                                        track = t,
                                        newQueue = list,
                                        contextTitle = "Recently played"
                                    )
                                },
                                onToggleLike = ::toggleLike,
                                onQuickQueue = ::addTrackToQueue,
                                onMoreClick = { t ->
                                    optionsSheetTrack = t
                                    optionsSheetPlaylistId = null
                                }
                            )

                            AppTab.QUEUE -> QueueScreen(
                                queue = queue,
                                queueIndex = queueIndex,
                                onJumpTo = { idx -> PlaybackEngine.jumpToIndex(context, idx) },
                                onMoveItem = { from, to -> PlaybackEngine.moveQueueItem(from, to) },
                                onAddPlaylist = { t ->
                                    playlistDialogTrack = t
                                    showPlaylistDialog = true
                                },
                                onOpenAddSongs = {
                                    addSongsTargetPlaylistId = null
                                    showAddToQueueDialog = true
                                },
                                onRemoveAt = { idx -> PlaybackEngine.removeQueueAt(idx) },
                                onClear = {
                                    PlaybackEngine.queue = emptyList()
                                    PlaybackEngine.queueIndex = 0
                                    PlaybackEngine.priorityCount = 0
                                    PlaybackEngine.stopAll()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Spotify-Style Now Playing Screen
        AnimatedVisibility(
            visible = playerExpanded && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            currentTrack?.let { track ->
                FullNowPlayingScreen(
                    track = track,
                    contextTitle = activeContextTitle,
                    queueCount = queue.size,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    currentTime = currentTime,
                    duration = duration,
                    shuffle = shuffle,
                    repeatMode = repeatMode,
                    playbackRate = playbackRate,
                    streamQuality = streamQuality,
                    eqPreset = eqPreset,
                    sleepRemainingSec = sleepRemainingSec,
                    sleepEndOfTrack = sleepEndOfTrack,
                    isLiked = likedIds.contains(track.videoId),
                    errorText = playerError,
                    onClose = { playerExpanded = false },
                    onTogglePlay = { PlaybackEngine.togglePlay(context) },
                    onPrev = { PlaybackEngine.prevTrack(context) },
                    onNext = { PlaybackEngine.nextTrack(context) },
                    onSeek = { sec -> PlaybackEngine.seekTo(sec) },
                    onToggleShuffle = {
                        PlaybackEngine.shuffle = !PlaybackEngine.shuffle
                        showToast(if (PlaybackEngine.shuffle) "Shuffle on" else "Shuffle off")
                    },
                    onCycleRepeat = {
                        PlaybackEngine.repeatMode = when (PlaybackEngine.repeatMode) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                        showToast(
                            when (PlaybackEngine.repeatMode) {
                                RepeatMode.OFF -> "Repeat off"
                                RepeatMode.ALL -> "Repeat all"
                                RepeatMode.ONE -> "Repeat current song"
                            }
                        )
                    },
                    onSelectRate = { r -> PlaybackEngine.setRate(r) },
                    onSelectQuality = { q ->
                        PlaybackEngine.setQuality(q)
                        store.saveQuality(q)
                        showToast("Quality set to ${q.label}")
                    },
                    onToggleLike = { toggleLike(track) },
                    onAddPlaylist = {
                        playlistDialogTrack = track
                        showPlaylistDialog = true
                    },
                    onOpenAddSongs = {
                        addSongsTargetPlaylistId = null
                        showAddToQueueDialog = true
                    },
                    onOpenQueueEditor = { showQueueEditorSheet = true },
                    onOpenLyrics = { showLyricsSheet = true },
                    onOpenSleepTimer = { showSleepDialog = true },
                    onOpenEq = { showEqDialog = true },
                    onShare = { shareTrack(track) },
                    onOpenMore = {
                        optionsSheetTrack = track
                        optionsSheetPlaylistId = null
                    }
                )
            }
        }

        // Draggable Queue Editor Sheet Overlay
        AnimatedVisibility(
            visible = showQueueEditorSheet,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            QueueEditorOverlay(
                queue = queue,
                queueIndex = queueIndex,
                onClose = { showQueueEditorSheet = false },
                onJumpTo = { idx -> PlaybackEngine.jumpToIndex(context, idx) },
                onMoveItem = { from, to -> PlaybackEngine.moveQueueItem(from, to) },
                onAddPlaylist = { t ->
                    playlistDialogTrack = t
                    showPlaylistDialog = true
                },
                onOpenAddSongs = {
                    addSongsTargetPlaylistId = null
                    showAddToQueueDialog = true
                },
                onRemoveAt = { idx -> PlaybackEngine.removeQueueAt(idx) },
                onClear = {
                    PlaybackEngine.queue = emptyList()
                    PlaybackEngine.queueIndex = 0
                    PlaybackEngine.priorityCount = 0
                    PlaybackEngine.stopAll()
                    showQueueEditorSheet = false
                }
            )
        }

        // Live Synced Lyrics Overlay Sheet
        AnimatedVisibility(
            visible = showLyricsSheet && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            currentTrack?.let { track ->
                LyricsSheetOverlay(
                    track = track,
                    currentTime = currentTime,
                    onSeek = { sec -> PlaybackEngine.seekTo(sec) },
                    onClose = { showLyricsSheet = false }
                )
            }
        }

        // Spotify Track Options ModalBottomSheet
        optionsSheetTrack?.let { t ->
            TrackOptionsBottomSheet(
                track = t,
                isLiked = likedIds.contains(t.videoId),
                canRemoveFromPlaylist = optionsSheetPlaylistId != null,
                onDismiss = {
                    optionsSheetTrack = null
                    optionsSheetPlaylistId = null
                },
                onPlayNow = {
                    PlaybackEngine.playTrackNow(context, t)
                    optionsSheetTrack = null
                },
                onAddToQueue = {
                    addTrackToQueue(t)
                    optionsSheetTrack = null
                },
                onPlayNext = {
                    playTrackNext(t)
                    optionsSheetTrack = null
                },
                onAddPlaylist = {
                    playlistDialogTrack = t
                    showPlaylistDialog = true
                    optionsSheetTrack = null
                },
                onToggleLike = {
                    toggleLike(t)
                    optionsSheetTrack = null
                },
                onStartRadio = {
                    startSongRadio(t)
                    optionsSheetTrack = null
                },
                onShare = {
                    shareTrack(t)
                    optionsSheetTrack = null
                },
                onRemoveFromPlaylist = {
                    val plId = optionsSheetPlaylistId
                    if (plId != null) {
                        val next = playlists.map { pl ->
                            if (pl.id == plId) pl.copy(tracks = pl.tracks.filterNot { it.videoId == t.videoId })
                            else pl
                        }
                        playlists = next
                        store.savePlaylists(next)
                        showToast("Removed from playlist")
                    }
                    optionsSheetTrack = null
                    optionsSheetPlaylistId = null
                }
            )
        }

        if (showAddToQueueDialog) {
            val candidatePool = remember(likedTracks, recentlyPlayed, freshTamilSongs) {
                (likedTracks + recentlyPlayed + freshTamilSongs).distinctBy { it.videoId }
            }
            val targetPl = addSongsTargetPlaylistId?.let { id -> playlists.find { it.id == id } }
            AddSongsDialog(
                title = if (targetPl != null) "Add Songs to ${targetPl.title}" else "Add Songs to Queue",
                isPlaylistTarget = targetPl != null,
                suggestions = candidatePool,
                jukeboxMode = jukeboxMode,
                onDismiss = {
                    showAddToQueueDialog = false
                    addSongsTargetPlaylistId = null
                },
                onAddToQueue = { track ->
                    if (targetPl != null) {
                        val next = playlists.map { pl ->
                            if (pl.id == targetPl.id && pl.tracks.none { it.videoId == track.videoId }) {
                                pl.copy(tracks = pl.tracks + track)
                            } else pl
                        }
                        playlists = next
                        store.savePlaylists(next)
                        showToast("Added to ${targetPl.title}")
                    } else {
                        addTrackToQueue(track)
                    }
                },
                onPlayNext = { track ->
                    playTrackNext(track)
                },
                onAddPlaylist = { track ->
                    playlistDialogTrack = track
                    showPlaylistDialog = true
                }
            )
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
                    showToast("Created playlist \"$title\"")
                },
                onAddToExisting = { plId ->
                    val target = playlistDialogTrack ?: return@PlaylistDialog
                    var targetName = "playlist"
                    val next = playlists.map { pl ->
                        if (pl.id == plId) {
                            targetName = pl.title
                            if (pl.tracks.none { it.videoId == target.videoId }) {
                                pl.copy(tracks = pl.tracks + target)
                            } else pl
                        } else pl
                    }
                    playlists = next
                    store.savePlaylists(next)
                    showPlaylistDialog = false
                    showToast("Saved to \"$targetName\"")
                }
            )
        }

        renameTargetPlaylist?.let { target ->
            RenamePlaylistDialog(
                currentTitle = target.title,
                onDismiss = { renameTargetPlaylist = null },
                onConfirm = { newName ->
                    val next = playlists.map { if (it.id == target.id) it.copy(title = newName) else it }
                    playlists = next
                    store.savePlaylists(next)
                    renameTargetPlaylist = null
                    showToast("Renamed to \"$newName\"")
                }
            )
        }

        deleteTargetPlaylist?.let { target ->
            AlertDialog(
                onDismissRequest = { deleteTargetPlaylist = null },
                containerColor = PanelSurface,
                title = { Text("Delete playlist?", color = TextBone, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Delete \"${target.title}\" (${target.tracks.size} songs)? This cannot be undone.",
                        color = TextSlate,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val next = playlists.filterNot { it.id == target.id }
                            playlists = next
                            store.savePlaylists(next)
                            if (detailSelection is DetailSelection.PlaylistDetail &&
                                (detailSelection as DetailSelection.PlaylistDetail).playlistId == target.id
                            ) {
                                detailSelection = null
                            }
                            deleteTargetPlaylist = null
                            showToast("Deleted \"${target.title}\"")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VermilionGlow, contentColor = Color.White)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetPlaylist = null }) {
                        Text("Cancel", color = TextSlate)
                    }
                }
            )
        }

        if (showSpotifyDialog) {
            SpotifyImportDialog(
                importing = spotifyImporting,
                errorText = spotifyImportError,
                onDismiss = { if (!spotifyImporting) showSpotifyDialog = false },
                onImport = { url -> importSpotifyPlaylist(url) }
            )
        }

        if (showSleepDialog) {
            SleepTimerDialog(
                remainingSec = sleepRemainingSec,
                endOfTrack = sleepEndOfTrack,
                onDismiss = { showSleepDialog = false },
                onSelectMinutes = { mins ->
                    PlaybackEngine.setSleepMinutes(mins)
                    showSleepDialog = false
                    showToast("Sleep timer set for $mins min")
                },
                onSelectEndOfTrack = {
                    PlaybackEngine.setSleepAfterSong()
                    showSleepDialog = false
                    showToast("Stopping at end of song")
                },
                onCancelTimer = {
                    PlaybackEngine.cancelSleepTimer()
                    showSleepDialog = false
                    showToast("Sleep timer turned off")
                }
            )
        }

        if (showEqDialog) {
            EqualizerDialog(
                currentPreset = eqPreset,
                onDismiss = { showEqDialog = false },
                onSelect = { preset ->
                    PlaybackEngine.setEq(preset)
                    store.saveEqPreset(preset)
                    showEqDialog = false
                    showToast("Equalizer: ${preset.label}")
                }
            )
        }

        if (showBackupDialog) {
            LibraryBackupDialog(
                store = store,
                onDismiss = { showBackupDialog = false },
                onImported = { newLiked, newPlaylists ->
                    likedTracks = newLiked
                    playlists = newPlaylists
                    showBackupDialog = false
                    showToast("Restored ${newPlaylists.size} playlists & ${newLiked.size} liked songs")
                }
            )
        }
    }
}

private fun greetingForHour(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

@Composable
private fun DiscoverScreen(
    stations: List<Station>,
    dailyMix: List<Track>,
    onRepeatMix: List<Track>,
    freshTamilSongs: List<Track>,
    recentlyPlayed: List<Track>,
    playlists: List<Playlist>,
    likedTracks: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onOpenStation: (Station) -> Unit,
    onPlayStation: (Station, Boolean) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onOpenMix: (String, String, List<Track>) -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportSpotify: () -> Unit,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onToggleLike: (Track) -> Unit,
    onQuickQueue: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    val likedPlaylist = remember(likedTracks) {
        Playlist(LIKED_PLAYLIST_ID, "Liked Songs", likedTracks)
    }
    val allUserPlaylists = remember(likedPlaylist, playlists) {
        listOf(likedPlaylist) + playlists
    }
    val quickPickPairs = remember(allUserPlaylists, stations) {
        val stationCards = stations.map { QuickPickItem(it.id, it.name, it.tracks.firstOrNull()?.thumbnail, isLiked = false, isStation = true, station = it, playlist = null) }
        val userCards = allUserPlaylists.map { QuickPickItem(it.id, it.title, it.tracks.firstOrNull()?.thumbnail, isLiked = it.id == LIKED_PLAYLIST_ID, isStation = false, station = null, playlist = it) }
        (userCards + stationCards).distinctBy { it.id }.take(6).chunked(2)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Spotify Greeting Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greetingForHour(),
                        color = TextBone,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Auromax Music",
                        color = TextSlate,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onImportSpotify,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = GlassElevated)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = "Import Spotify", tint = TextBone)
                    }
                    FilledTonalIconButton(
                        onClick = onCreatePlaylist,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = GlassElevated)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Playlist", tint = TextBone)
                    }
                }
            }
        }

        // Spotify 2-Column Compact Quick Picks Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickPickPairs.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { pick ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GlassElevated)
                                    .clickable {
                                        if (pick.isStation && pick.station != null) {
                                            onOpenStation(pick.station)
                                        } else {
                                            onOpenPlaylist(pick.id)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .background(
                                            if (pick.isLiked) {
                                                Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
                                            } else {
                                                Brush.linearGradient(listOf(PanelSurface, GlassElevated))
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!pick.thumb.isNullOrBlank()) {
                                        AsyncImage(
                                            model = pick.thumb,
                                            contentDescription = pick.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (pick.isLiked) Icons.Rounded.Favorite else Icons.Rounded.MusicNote,
                                            contentDescription = pick.title,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = pick.title,
                                    color = TextBone,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Recently Played Songs
        if (recentlyPlayed.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recently played",
                        color = TextBone,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentlyPlayed.take(14), key = { "recent_${it.videoId}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(128.dp)
                                    .clickable {
                                        onPlayTrack(track, recentlyPlayed, "Recently played")
                                    }
                            ) {
                                AsyncImage(
                                    model = track.thumbnail,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(128.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GlassElevated)
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = track.title,
                                    color = TextBone,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    color = TextSlate,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Your Playlists (next to Recently Played)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your playlists",
                        color = TextBone,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Import Spotify",
                        color = CyanSignal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onImportSpotify() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(allUserPlaylists, key = { "home_pl_${it.id}" }) { pl ->
                        val isLikedPl = pl.id == LIKED_PLAYLIST_ID
                        Column(
                            modifier = Modifier
                                .width(142.dp)
                                .clickable { onOpenPlaylist(pl.id) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(142.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isLikedPl) {
                                            Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFF8E8EE5)))
                                        } else {
                                            Brush.linearGradient(listOf(GlassElevated, PanelSurface))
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
                                        imageVector = if (isLikedPl) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = pl.title,
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                if (pl.tracks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(CyanSignal)
                                            .clickable { onPlayPlaylist(pl) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${pl.title}",
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = pl.title,
                                color = TextBone,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pl.tracks.size} ${if (pl.tracks.size == 1) "song" else "songs"}",
                                color = TextSlate,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Popular Tamil Playlists (20+ songs each, auto-expanding; tap card to open full playlist)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tamil playlists",
                    color = TextBone,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(stations, key = { "st_card_${it.id}" }) { st ->
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clickable { onOpenStation(st) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(156.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GlassElevated)
                            ) {
                                AsyncImage(
                                    model = st.tracks.firstOrNull()?.thumbnail,
                                    contentDescription = st.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(CyanSignal)
                                        .clickable { onPlayStation(st, false) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = "Play ${st.name}",
                                        tint = Color.Black,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = st.name,
                                color = TextBone,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${st.tracks.size} songs • Auto-expands",
                                color = TextSlate,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Made For You Mixes
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Made for you",
                    color = TextBone,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MixCard(
                        title = "Daily Mix 1",
                        subtitle = "Based on your Tamil favorites",
                        thumb = dailyMix.firstOrNull()?.thumbnail,
                        gradientColors = listOf(Color(0xFF1F4E5F), Color(0xFF12232E)),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenMix("Daily Mix 1", "Tailored from your liked & recent tracks", dailyMix) }
                    )
                    MixCard(
                        title = "On Repeat",
                        subtitle = "Songs you keep coming back to",
                        thumb = onRepeatMix.firstOrNull()?.thumbnail,
                        gradientColors = listOf(Color(0xFF5D2A42), Color(0xFF28121D)),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenMix("On Repeat", "Your top recent replays", onRepeatMix) }
                    )
                }
            }
        }

        // Newly Released Tamil Songs
        item {
            Text(
                text = "Newly released Tamil songs",
                color = TextBone,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        itemsIndexed(freshTamilSongs.take(10), key = { _, t -> "fresh_${t.videoId}" }) { idx, track ->
            TrackListItem(
                track = track,
                index = idx,
                isCurrent = currentTrack?.videoId == track.videoId,
                isPlaying = isPlaying,
                isLiked = likedIds.contains(track.videoId),
                onPlay = { onPlayTrack(track, freshTamilSongs, "Newly released Tamil songs") },
                onToggleLike = { onToggleLike(track) },
                onQuickQueue = { onQuickQueue(track) },
                onMore = { onMoreClick(track) }
            )
        }
    }
}

private data class QuickPickItem(
    val id: String,
    val title: String,
    val thumb: String?,
    val isLiked: Boolean,
    val isStation: Boolean,
    val station: Station?,
    val playlist: Playlist?
)

@Composable
private fun MixCard(
    title: String,
    subtitle: String,
    thumb: String?,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(gradientColors))
            .clickable { onClick() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!thumb.isNullOrBlank()) {
            AsyncImage(
                model = thumb,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        }
        Text(title, color = TextBone, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, color = TextSlate, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private data class PlaylistDetailData(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>,
    val isStation: Boolean,
    val station: Station?,
    val isCustomPlaylist: Boolean,
    val isLikedPlaylist: Boolean
)

@Composable
private fun PlaylistDetailView(
    data: PlaylistDetailData,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onBack: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleLike: (Track) -> Unit,
    onQuickQueue: (Track) -> Unit,
    onMoreClick: (Track) -> Unit,
    onAddSongsToPlaylist: (() -> Unit)?,
    onSaveCopy: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var filterQuery by remember { mutableStateOf("") }
    val dominant by rememberDominantColor(data.tracks.firstOrNull()?.thumbnail, Color(0xFF282828))
    val filteredTracks = remember(data.tracks, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) data.tracks
        else data.tracks.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to dominant.copy(alpha = 0.65f),
                        0.36f to ObsidianBg,
                        1.0f to ObsidianBg
                    )
                )
            ),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = TextBone)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (onAddSongsToPlaylist != null) {
                            IconButton(onClick = onAddSongsToPlaylist) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add songs", tint = TextBone)
                            }
                        }
                        if (onSaveCopy != null) {
                            TextButton(onClick = onSaveCopy) {
                                Text("Save Copy", color = CyanSignal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (onRename != null) {
                            IconButton(onClick = onRename) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = TextBone)
                            }
                        }
                        if (onDelete != null) {
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = VermilionGlow)
                            }
                        }
                    }
                }

                // Collage Cover Art (2x2 or Liked gradient)
                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (data.isLikedPlaylist) {
                                Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
                            } else {
                                Brush.linearGradient(listOf(GlassElevated, PanelSurface))
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbs = data.tracks.map { it.thumbnail }.filter { it.isNotBlank() }.take(4)
                    when {
                        thumbs.size >= 4 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(modifier = Modifier.weight(1f)) {
                                    AsyncImage(thumbs[0], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                    AsyncImage(thumbs[1], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                }
                                Row(modifier = Modifier.weight(1f)) {
                                    AsyncImage(thumbs[2], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                    AsyncImage(thumbs[3], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                        thumbs.isNotEmpty() -> {
                            AsyncImage(thumbs.first(), data.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        else -> {
                            Icon(
                                if (data.isLikedPlaylist) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = data.title,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }
                }

                Text(data.title, color = TextBone, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${data.subtitle} • ${data.tracks.size} ${if (data.tracks.size == 1) "song" else "songs"}",
                    color = TextSlate,
                    fontSize = 13.sp
                )

                // Find in playlist filter + Play / Shuffle FABs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Find in playlist", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSlate, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0x28FFFFFF),
                            unfocusedContainerColor = Color(0x18FFFFFF),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                    IconButton(
                        onClick = { onPlayAll(true) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(GlassElevated)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle play", tint = CyanSignal)
                    }
                    IconButton(
                        onClick = { onPlayAll(false) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(CyanSignal)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = Color.Black, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        if (filteredTracks.isEmpty()) {
            item {
                Text(
                    text = if (data.tracks.isEmpty()) "No songs here yet." else "No songs match \"$filterQuery\".",
                    color = TextSlate,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }

        itemsIndexed(filteredTracks, key = { idx, t -> "${data.id}_${t.videoId}_$idx" }) { idx, track ->
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)) {
                TrackListItem(
                    track = track,
                    index = idx,
                    isCurrent = currentTrack?.videoId == track.videoId,
                    isPlaying = isPlaying,
                    isLiked = likedIds.contains(track.videoId),
                    onPlay = { onPlayTrack(track) },
                    onToggleLike = { onToggleLike(track) },
                    onQuickQueue = { onQuickQueue(track) },
                    onMore = { onMoreClick(track) }
                )
            }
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
    searchHistory: List<String>,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    results: List<Track>,
    searching: Boolean,
    error: String?,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onPlayTrack: (Track) -> Unit,
    onToggleLike: (Track) -> Unit,
    onQuickQueue: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Search",
                color = TextBone,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (jukeboxMode) "What do you want to listen to? (Jukebox on)"
                        else "What do you want to listen to?"
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextBone) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSlate)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassElevated,
                    unfocusedContainerColor = GlassElevated,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PanelSurface)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (jukeboxMode) "Jukebox Mode: On" else "Single Songs Only",
                        color = TextBone,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (jukeboxMode) "Includes jukeboxes & full albums" else "Filters out jukeboxes & long mixes",
                        color = TextSlate,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = jukeboxMode,
                    onCheckedChange = onToggleJukeboxMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = CyanSignal
                    )
                )
            }
        }

        if (query.isBlank()) {
            if (searchHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent searches", color = TextBone, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = TextSlate, fontSize = 12.sp)
                        }
                    }
                }
                items(searchHistory, key = { "sh_$it" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onQueryChange(item)
                                onSubmitSearch()
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = TextSlate, modifier = Modifier.size(18.dp))
                        Text(item, color = TextBone, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRemoveHistory(item) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = TextSlate, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            item {
                Text("Browse all", color = TextBone, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            items(SEARCH_CATEGORIES.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { cat ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(84.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(cat.colorA, cat.colorB)))
                                .clickable {
                                    onQueryChange(cat.query)
                                    onSubmitSearch()
                                }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = cat.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        } else {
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
                item { Text(text = msg, color = VermilionGlow, fontSize = 13.sp) }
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
                    onQuickQueue = { onQuickQueue(track) },
                    onMore = { onMoreClick(track) }
                )
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    likedTracks: List<Track>,
    playlists: List<Playlist>,
    recentlyPlayed: List<Track>,
    onClearHistory: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onImportSpotify: () -> Unit,
    onRequestDeletePlaylist: (Playlist) -> Unit,
    onOpenBackup: () -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onQuickQueue: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    val likedPlaylist = remember(likedTracks) {
        Playlist(LIKED_PLAYLIST_ID, "Liked Songs", likedTracks)
    }
    val allPlaylists = remember(likedPlaylist, playlists) {
        listOf(likedPlaylist) + playlists
    }
    var librarySection by remember { mutableIntStateOf(0) } // 0 = Playlists, 1 = History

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
                Text("Your Library", color = TextBone, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onOpenBackup) {
                        Icon(Icons.Rounded.ImportExport, contentDescription = "Backup & Restore", tint = TextSlate)
                    }
                    IconButton(onClick = onImportSpotify) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = "Import Spotify", tint = CyanSignal)
                    }
                    IconButton(onClick = onCreateNewPlaylist) {
                        Icon(Icons.Rounded.Add, contentDescription = "New playlist", tint = TextBone)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = librarySection == 0,
                    onClick = { librarySection = 0 },
                    label = { Text("Playlists (${allPlaylists.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanSignal,
                        selectedLabelColor = Color.Black,
                        containerColor = GlassElevated,
                        labelColor = TextBone
                    )
                )
                FilterChip(
                    selected = librarySection == 1,
                    onClick = { librarySection = 1 },
                    label = { Text("History (${recentlyPlayed.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanSignal,
                        selectedLabelColor = Color.Black,
                        containerColor = GlassElevated,
                        labelColor = TextBone
                    )
                )
            }
        }

        if (librarySection == 0) {
            items(allPlaylists, key = { it.id }) { pl ->
                val isLikedPl = pl.id == LIKED_PLAYLIST_ID
                val thumb = pl.tracks.firstOrNull()?.thumbnail
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenPlaylist(pl.id) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isLikedPl) {
                                    Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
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
                                imageVector = if (isLikedPl) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = pl.title,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.title, color = TextBone, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            text = if (isLikedPl) "Playlist • ${pl.tracks.size} songs" else "${pl.tracks.size} songs",
                            color = TextSlate,
                            fontSize = 12.sp
                        )
                    }
                    if (pl.tracks.isNotEmpty()) {
                        IconButton(onClick = { onPlayPlaylist(pl) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${pl.title}", tint = CyanSignal)
                        }
                    }
                    if (!isLikedPl) {
                        IconButton(onClick = { onRequestDeletePlaylist(pl) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = TextSlate)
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
                    Text("Played songs history", color = TextBone, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (recentlyPlayed.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = VermilionGlow, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (recentlyPlayed.isEmpty()) {
                item {
                    Text("Songs you play will appear here.", color = TextSlate, fontSize = 13.sp)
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
                    onQuickQueue = { onQuickQueue(t) },
                    onMore = { onMoreClick(t) }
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
    onMoveItem: (Int, Int) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onOpenAddSongs: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClear: () -> Unit
) {
    ReorderableQueueContent(
        queue = queue,
        queueIndex = queueIndex,
        onJumpTo = onJumpTo,
        onMoveItem = onMoveItem,
        onAddPlaylist = onAddPlaylist,
        onOpenAddSongs = onOpenAddSongs,
        onRemoveAt = onRemoveAt,
        onClear = onClear
    )
}

@Composable
private fun QueueEditorOverlay(
    queue: List<Track>,
    queueIndex: Int,
    onClose: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onOpenAddSongs: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClear: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .clickable(interactionSource = interactionSource, indication = null) { }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ReorderableQueueContent(
            queue = queue,
            queueIndex = queueIndex,
            onJumpTo = onJumpTo,
            onMoveItem = onMoveItem,
            onAddPlaylist = onAddPlaylist,
            onOpenAddSongs = onOpenAddSongs,
            onRemoveAt = onRemoveAt,
            onClear = onClear,
            headerEndAction = {
                TextButton(onClick = onClose) {
                    Text("Done", color = CyanSignal, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ReorderableQueueContent(
    queue: List<Track>,
    queueIndex: Int,
    onJumpTo: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onAddPlaylist: (Track) -> Unit,
    onOpenAddSongs: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClear: () -> Unit,
    headerEndAction: (@Composable () -> Unit)? = null
) {
    val keyedQueue = remember(queue) {
        val seen = mutableMapOf<String, Int>()
        queue.map { track ->
            val count = seen.getOrDefault(track.videoId, 0)
            seen[track.videoId] = count + 1
            "${track.videoId}_#$count" to track
        }
    }
    val listState = rememberLazyListState()
    val latestKeyedQueue by rememberUpdatedState(keyedQueue)
    val latestOnMove by rememberUpdatedState(onMoveItem)
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Queue (${queue.size})",
                    color = TextBone,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Drag handle to reorder songs",
                    color = TextSlate,
                    fontSize = 12.sp
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(CyanSignal)
                        .clickable { onOpenAddSongs() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Text("Add Songs", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (queue.isNotEmpty()) {
                    TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Clear", color = VermilionGlow, fontSize = 12.sp)
                    }
                }
                headerEndAction?.invoke()
            }
        }

        if (queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelSurface)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Queue is empty", color = TextSlate, fontSize = 14.sp)
                    Button(
                        onClick = onOpenAddSongs,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Songs", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(keyedQueue, key = { _, pair -> pair.first }) { idx, (itemKey, track) ->
                    val active = idx == queueIndex
                    val isDragging = draggingKey == itemKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragDeltaY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isDragging -> Color(0xFF2D2D2D)
                                    active -> GlassElevated
                                    else -> PanelSurface
                                }
                            )
                            .clickable { onJumpTo(idx) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pointerInput(itemKey) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingKey = itemKey
                                            dragDeltaY = 0f
                                        },
                                        onDragEnd = {
                                            draggingKey = null
                                            dragDeltaY = 0f
                                        },
                                        onDragCancel = {
                                            draggingKey = null
                                            dragDeltaY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDeltaY += dragAmount.y
                                            val curList = latestKeyedQueue
                                            val curIndex = curList.indexOfFirst { it.first == itemKey }
                                            if (curIndex < 0) return@detectDragGestures
                                            val visible = listState.layoutInfo.visibleItemsInfo
                                            val curInfo = visible.firstOrNull { it.key == itemKey }
                                                ?: return@detectDragGestures
                                            val curCenter = curInfo.offset + dragDeltaY + curInfo.size / 2f
                                            val hovered = visible.firstOrNull { other ->
                                                other.key != itemKey &&
                                                    other.index in curList.indices &&
                                                    ((other.index > curIndex && curCenter > other.offset + other.size / 2f) ||
                                                        (other.index < curIndex && curCenter < other.offset + other.size / 2f))
                                            }
                                            if (hovered != null) {
                                                latestOnMove(curIndex, hovered.index)
                                                dragDeltaY -= (hovered.offset - curInfo.offset)
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = if (isDragging) CyanSignal else TextSlate,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AsyncImage(
                            model = track.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = if (active) CyanSignal else TextBone,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(track.artist, color = TextSlate, fontSize = 12.sp, maxLines = 1)
                        }

                        IconButton(onClick = { onAddPlaylist(track) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Save to playlist", tint = TextSlate, modifier = Modifier.size(18.dp))
                        }

                        IconButton(onClick = { onRemoveAt(idx) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = TextSlate, modifier = Modifier.size(16.dp))
                        }
                    }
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
    onQuickQueue: () -> Unit,
    onMore: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isCurrent) 1.005f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rowScale"
    )
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .background(if (swipeOffsetX > 12f) CyanSignal.copy(alpha = 0.22f) else Color.Transparent)
    ) {
        if (swipeOffsetX > 24f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(18.dp))
                Text("Queue", color = CyanSignal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.roundToInt(), 0) }
                .clip(RoundedCornerShape(10.dp))
                .background(if (isCurrent) GlassElevated else Color.Transparent)
                .pointerInput(track.videoId) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (swipeOffsetX > 110f) {
                                onQuickQueue()
                            }
                            swipeOffsetX = 0f
                        },
                        onDragCancel = { swipeOffsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            if (dragAmount > 0 || swipeOffsetX > 0) {
                                change.consume()
                                swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(0f, 165f)
                            }
                        }
                    )
                }
                .clickable { onPlay() }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isCurrent) {
                LiveEqBars(isPlaying = isPlaying, color = CyanSignal)
            } else {
                Text(
                    text = String.format("%d", index + 1),
                    color = TextSlate,
                    fontSize = 13.sp,
                    modifier = Modifier.width(18.dp)
                )
            }
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isCurrent) CyanSignal else TextBone,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.duration}",
                    color = TextSlate,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) CyanSignal else TextSlate,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onMore, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = TextSlate,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerDock(
    track: Track,
    isPlaying: Boolean,
    isLiked: Boolean,
    dominantTint: Color,
    progress: Float,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit
) {
    var dragX by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(dominantTint.copy(alpha = 0.72f), Color(0xFF282828))
                )
            )
            .pointerInput(track.videoId) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragX < -95f -> onNext()
                            dragX > 95f -> onPrev()
                        }
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragX += amount
                    }
                )
            }
            .clickable { onExpand() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track.artist,
                    color = TextSlate,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) CyanSignal else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = Color.White,
            trackColor = Color(0x33FFFFFF)
        )
    }
}

@Composable
private fun FullNowPlayingScreen(
    track: Track,
    contextTitle: String,
    queueCount: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentTime: Float,
    duration: Float,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    playbackRate: Float,
    streamQuality: StreamQuality,
    eqPreset: EqPreset,
    sleepRemainingSec: Int,
    sleepEndOfTrack: Boolean,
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
    onAddPlaylist: () -> Unit,
    onOpenAddSongs: () -> Unit,
    onOpenQueueEditor: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEq: () -> Unit,
    onShare: () -> Unit,
    onOpenMore: () -> Unit
) {
    val dominantTint by rememberDominantColor(track.thumbnail, fallback = Color(0xFF282828))
    var useVisualizerDeck by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to dominantTint.copy(alpha = 0.85f),
                        0.55f to ObsidianBg,
                        1.0f to Color(0xFF0A0A0A)
                    )
                )
            )
            .clickable(interactionSource = interactionSource, indication = null) { }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Spotify Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isBuffering) "BUFFERING AUDIO" else "PLAYING FROM",
                    color = TextSlate,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = contextTitle,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenMore) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Track options", tint = Color.White)
            }
        }

        // Artwork Area (Spotify crisp square cover by default, switchable to Spectrum Visualizer)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (useVisualizerDeck) {
                OrbitalSpectrumDeck(
                    thumbnailUrl = track.thumbnail,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering
                )
            } else {
                SquareAlbumArt(
                    thumbnailUrl = track.thumbnail,
                    accentColor = dominantTint,
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
            }
        }

        errorText?.let {
            Text(
                text = it,
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(VermilionGlow.copy(alpha = 0.35f))
                    .padding(10.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Title, Artist & Like / Playlist Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist,
                        color = TextSlate,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onAddPlaylist) {
                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add to playlist", tint = Color.White)
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) CyanSignal else Color.White
                    )
                }
            }

            // Thin Interactive Spotify Scrubber + Timestamps
            WaveformSeekBar(
                currentTime = currentTime,
                duration = duration,
                onSeek = onSeek
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTimecode(currentTime), color = TextSlate, fontSize = 11.sp)
                Text(
                    if (duration > 0f) formatTimecode(duration) else track.duration,
                    color = TextSlate,
                    fontSize = 11.sp
                )
            }

            // Standard Spotify Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffle) CyanSignal else TextSlate,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Prev", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != RepeatMode.OFF) CyanSignal else TextSlate,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Utility Bar: Queue, Add Songs, Lyrics, Sleep Timer, EQ, Quality, Speed, Art/Deck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerActionChip(
                    icon = Icons.Rounded.Add,
                    label = "Add to Queue",
                    active = false,
                    onClick = onOpenAddSongs
                )
                PlayerActionChip(
                    icon = Icons.Rounded.DragHandle,
                    label = "Edit Queue ($queueCount)",
                    active = false,
                    onClick = onOpenQueueEditor
                )
                PlayerActionChip(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lyrics",
                    active = false,
                    onClick = onOpenLyrics
                )
                val sleepLabel = when {
                    sleepEndOfTrack -> "Sleep: Song End"
                    sleepRemainingSec > 0 -> "Sleep ${sleepRemainingSec / 60}m"
                    else -> "Sleep"
                }
                PlayerActionChip(
                    icon = Icons.Rounded.Bedtime,
                    label = sleepLabel,
                    active = sleepEndOfTrack || sleepRemainingSec > 0,
                    onClick = onOpenSleepTimer
                )
                PlayerActionChip(
                    icon = Icons.Rounded.GraphicEq,
                    label = if (eqPreset == EqPreset.FLAT) "EQ" else eqPreset.label,
                    active = eqPreset != EqPreset.FLAT,
                    onClick = onOpenEq
                )
                Box {
                    PlayerActionChip(
                        icon = Icons.Rounded.HighQuality,
                        label = streamQuality.label,
                        active = streamQuality != StreamQuality.AUTO,
                        onClick = { showQualityMenu = true }
                    )
                    DropdownMenu(
                        expanded = showQualityMenu,
                        onDismissRequest = { showQualityMenu = false },
                        modifier = Modifier.background(GlassElevated)
                    ) {
                        StreamQuality.entries.forEach { q ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${q.label} (${q.badge})",
                                        color = if (q == streamQuality) CyanSignal else Color.White,
                                        fontWeight = if (q == streamQuality) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectQuality(q)
                                    showQualityMenu = false
                                }
                            )
                        }
                    }
                }
                PlayerActionChip(
                    icon = Icons.Rounded.Speed,
                    label = "${playbackRate}x",
                    active = playbackRate != 1.0f,
                    onClick = {
                        val rates = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                        val next = rates[(rates.indexOf(playbackRate) + 1) % rates.size]
                        onSelectRate(next)
                    }
                )
                PlayerActionChip(
                    icon = if (useVisualizerDeck) Icons.Rounded.Album else Icons.Rounded.Equalizer,
                    label = if (useVisualizerDeck) "Cover" else "Deck",
                    active = useVisualizerDeck,
                    onClick = { useVisualizerDeck = !useVisualizerDeck }
                )
                PlayerActionChip(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    active = false,
                    onClick = onShare
                )
            }
        }
    }
}

@Composable
private fun PlayerActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) CyanSignal.copy(alpha = 0.2f) else Color(0x1EFFFFFF))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (active) CyanSignal else Color.White,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = if (active) CyanSignal else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LyricsSheetOverlay(
    track: Track,
    currentTime: Float,
    onSeek: (Float) -> Unit,
    onClose: () -> Unit
) {
    val dominant by rememberDominantColor(track.thumbnail, fallback = Color(0xFF282828))
    var loading by remember(track.videoId) { mutableStateOf(true) }
    var payload by remember(track.videoId) { mutableStateOf<LyricsPayload?>(null) }
    var errorText by remember(track.videoId) { mutableStateOf<String?>(null) }

    LaunchedEffect(track.videoId) {
        loading = true
        errorText = null
        SuryaApi.fetchLyrics(track.title, track.artist)
            .onSuccess { payload = it }
            .onFailure { errorText = it.message ?: "No lyrics found" }
        loading = false
    }

    val listState = rememberLazyListState()
    val synced = payload?.syncedLines.orEmpty()
    val activeLineIdx = remember(synced, currentTime) {
        if (synced.isEmpty()) -1
        else synced.indexOfLast { it.timeSec <= currentTime + 0.35f }
    }

    LaunchedEffect(activeLineIdx) {
        if (activeLineIdx >= 0) {
            runCatching { listState.animateScrollToItem((activeLineIdx - 2).coerceAtLeast(0)) }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .background(
                Brush.verticalGradient(listOf(dominant.copy(alpha = 0.9f), ObsidianBg))
            )
            .clickable(interactionSource = interactionSource, indication = null) { }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = Color(0xCCFFFFFF), fontSize = 12.sp, maxLines = 1)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close lyrics", tint = Color.White)
            }
        }

        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
            synced.isNotEmpty() -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(synced) { idx, line ->
                        val isActive = idx == activeLineIdx
                        Text(
                            text = line.text,
                            color = if (isActive) Color.White else Color(0x7AFFFFFF),
                            fontSize = if (isActive) 22.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeek(line.timeSec) }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
            !payload?.plainLyrics.isNullOrBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = payload?.plainLyrics.orEmpty(),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 28.sp
                    )
                }
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = errorText ?: "Lyrics unavailable for this song yet.",
                        color = Color(0xCCFFFFFF),
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackOptionsBottomSheet(
    track: Track,
    isLiked: Boolean,
    canRemoveFromPlaylist: Boolean,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onAddPlaylist: () -> Unit,
    onToggleLike: () -> Unit,
    onStartRadio: () -> Unit,
    onShare: () -> Unit,
    onRemoveFromPlaylist: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PanelSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = track.thumbnail,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = TextBone, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = TextSlate, fontSize = 12.sp, maxLines = 1)
                }
            }
            HorizontalDivider(color = Color(0x18FFFFFF))
            SheetOptionRow(Icons.Rounded.PlayArrow, "Play now", onPlayNow)
            SheetOptionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to queue", onAddToQueue)
            SheetOptionRow(Icons.Rounded.QueuePlayNext, "Play next", onPlayNext)
            SheetOptionRow(Icons.Rounded.AddCircleOutline, "Add to playlist", onAddPlaylist)
            SheetOptionRow(
                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isLiked) "Remove from Liked Songs" else "Save to Liked Songs",
                onToggleLike,
                tint = if (isLiked) CyanSignal else TextBone
            )
            SheetOptionRow(Icons.Rounded.Radio, "Go to song radio", onStartRadio)
            SheetOptionRow(Icons.Rounded.Share, "Share song", onShare)
            if (canRemoveFromPlaylist) {
                SheetOptionRow(Icons.Rounded.RemoveCircleOutline, "Remove from this playlist", onRemoveFromPlaylist, tint = VermilionGlow)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SheetOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color = TextBone
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        Text(title, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AddSongsDialog(
    title: String,
    isPlaylistTarget: Boolean,
    suggestions: List<Track>,
    jukeboxMode: Boolean,
    onDismiss: () -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddPlaylist: (Track) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var addedIds by remember { mutableStateOf(setOf<String>()) }
    var searchGen by remember { mutableIntStateOf(0) }

    fun runModalSearch(qStr: String = query) {
        val q = qStr.trim()
        if (q.isEmpty()) {
            results = emptyList()
            errorText = null
            searching = false
            return
        }
        val gen = ++searchGen
        searching = true
        errorText = null
        scope.launch {
            SuryaApi.searchYouTube(q, jukeboxMode)
                .onSuccess { if (gen == searchGen) results = it }
                .onFailure { if (gen == searchGen) errorText = it.message ?: "Search failed" }
            if (gen == searchGen) searching = false
        }
    }

    LaunchedEffect(query, jukeboxMode) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            errorText = null
            searching = false
            return@LaunchedEffect
        }
        delay(380)
        runModalSearch(q)
    }

    val shownTracks = if (query.isNotBlank() && results.isNotEmpty()) results else suggestions

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text(title, color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search songs...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSlate) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runModalSearch() })
                )

                if (searching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CyanSignal)
                }

                errorText?.let { Text(it, color = VermilionGlow, fontSize = 12.sp) }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(shownTracks, key = { "addq_${it.videoId}" }) { track ->
                        val justAdded = addedIds.contains(track.videoId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(GlassElevated)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AsyncImage(
                                model = track.thumbnail,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, color = TextBone, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, color = TextSlate, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!isPlaylistTarget) {
                                IconButton(onClick = { onAddPlaylist(track) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Save to playlist", tint = TextSlate, modifier = Modifier.size(16.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CyanSignal)
                                        .clickable {
                                            onPlayNext(track)
                                            addedIds = addedIds + track.videoId
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text("Next", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, CyanSignal.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        onAddToQueue(track)
                                        addedIds = addedIds + track.videoId
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    if (justAdded) "Added" else "+ Add",
                                    color = CyanSignal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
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
        title = { Text(if (track != null) "Add to playlist" else "New playlist", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (track != null && playlists.isNotEmpty()) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(GlassElevated)
                                .clickable { onAddToExisting(pl.id) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pl.title, color = TextBone, fontWeight = FontWeight.Medium)
                            Text("${pl.tracks.size}", color = CyanSignal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Give your playlist a name") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
            ) {
                Text("Create", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSlate) }
        }
    )
}

@Composable
private fun RenamePlaylistDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text("Rename playlist", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
            ) { Text("Save", fontWeight = FontWeight.Bold) }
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
        title = { Text("Import Spotify playlist", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a public Spotify playlist link to import matching songs into Auromax.",
                    color = TextSlate,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text("https://open.spotify.com/playlist/...") },
                    singleLine = true,
                    enabled = !importing
                )
                if (importing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanSignal, strokeWidth = 2.dp)
                        Text("Matching tracks...", color = CyanSignal, fontSize = 12.sp)
                    }
                }
                errorText?.let { Text(it, color = VermilionGlow, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (url.isNotBlank()) onImport(url) },
                enabled = !importing && url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
            ) { Text(if (importing) "Importing..." else "Import", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !importing) { Text("Cancel", color = TextSlate) }
        }
    )
}

@Composable
private fun SleepTimerDialog(
    remainingSec: Int,
    endOfTrack: Boolean,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text("Sleep timer", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 15, 30, 45, 60).forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(GlassElevated)
                            .clickable { onSelectMinutes(mins) }
                            .padding(12.dp)
                    ) {
                        Text("$mins minutes", color = TextBone, fontSize = 14.sp)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (endOfTrack) CyanSignal.copy(alpha = 0.2f) else GlassElevated)
                        .clickable { onSelectEndOfTrack() }
                        .padding(12.dp)
                ) {
                    Text("End of track", color = if (endOfTrack) CyanSignal else TextBone, fontSize = 14.sp)
                }
                if (remainingSec > 0 || endOfTrack) {
                    TextButton(onClick = onCancelTimer) {
                        Text("Turn off timer", color = VermilionGlow)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSlate) }
        }
    )
}

@Composable
private fun EqualizerDialog(
    currentPreset: EqPreset,
    onDismiss: () -> Unit,
    onSelect: (EqPreset) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text("Equalizer presets", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EqPreset.entries.forEach { preset ->
                    val active = preset == currentPreset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) CyanSignal.copy(alpha = 0.2f) else GlassElevated)
                            .clickable { onSelect(preset) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(preset.label, color = if (active) CyanSignal else TextBone, fontWeight = FontWeight.Medium)
                        if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSlate) }
        }
    )
}

@Composable
private fun LibraryBackupDialog(
    store: LocalStore,
    onDismiss: () -> Unit,
    onImported: (List<Track>, List<Playlist>) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var pasteJson by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelSurface,
        title = { Text("Backup & Restore Library", color = TextBone, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val json = store.exportLibraryJson()
                        clipboard.setText(AnnotatedString(json))
                        status = "Library backup copied to clipboard!"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color.Black)
                ) {
                    Text("Copy Library Backup JSON", fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = pasteJson,
                    onValueChange = { pasteJson = it },
                    placeholder = { Text("Paste backup JSON here to restore", fontSize = 12.sp) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                status?.let {
                    Text(it, color = CyanSignal, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    runCatching { store.importLibraryJson(pasteJson) }
                        .onSuccess { (liked, pls) -> onImported(liked, pls) }
                        .onFailure { status = "Invalid backup JSON." }
                },
                enabled = pasteJson.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = GlassElevated, contentColor = Color.White)
            ) {
                Text("Restore")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSlate) }
        }
    )
}

@Composable
private fun PersistentWebViewHost() {
    Box(
        modifier = Modifier
            .size(240.dp, 220.dp)
            .alpha(0f)
    ) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).also { frame ->
                    PlaybackEngine.attachToContainer(frame, ctx.applicationContext)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun formatTimecode(seconds: Float): String {
    if (seconds <= 0f) return "0:00"
    val total = seconds.toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
