import { useCallback, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, type User } from 'firebase/auth';
import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  onSnapshot,
  query,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore';
import {
  Clock,
  Compass,
  Disc3,
  ExternalLink,
  Heart,
  Link2,
  ListMusic,
  LogOut,
  Menu,
  Play,
  Plus,
  Search,
  Shuffle,
  Smartphone,
  Trash2,
  X,
} from 'lucide-react';
import { CURATED_STATIONS } from './data/curatedStations';
import {
  auth,
  db,
  getStandaloneUrl,
  handleFirestoreError,
  isPopupBlockedOrEmbeddedError,
  normalizeLocalhostForAuth,
  OperationType,
  signInWithGoogle,
  signOutUser,
} from './firebase';
import { useYouTubePlayer } from './hooks/useYouTubePlayer';
import { PlayerBar } from './components/PlayerBar';
import { StageDrawer } from './components/StageDrawer';
import { TrackRow } from './components/TrackRow';
import { PlaylistModal } from './components/PlaylistModal';
import type {
  LikedTrack,
  ListeningHistoryItem,
  Playlist,
  RepeatMode,
  Station,
  Track,
  ViewMode,
} from './types';

const MOODS = ['All', 'New Tamil', 'Romantic', 'Energetic', 'ARR', 'Yuvan'];
const SEARCH_SUGGESTIONS = [
  'Sai Abhyankkar',
  'Anirudh Ravichander Tamil',
  'A.R. Rahman Tamil',
  'Yuvan Shankar Raja',
  'G.V. Prakash Tamil',
  'Ilaiyaraaja Melody',
];

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authPopupNotice, setAuthPopupNotice] = useState<string | null>(null);

  const [view, setView] = useState<ViewMode>('discover');
  const [libraryTab, setLibraryTab] = useState<'liked' | 'playlists'>('liked');
  const [activePlaylistId, setActivePlaylistId] = useState<string | null>(null);
  const [selectedMood, setSelectedMood] = useState('All');
  const [featuredStation, setFeaturedStation] = useState<Station>(CURATED_STATIONS[0]);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  // Search & URL resolve
  const [searchInput, setSearchInput] = useState('');
  const [searchResults, setSearchResults] = useState<Track[]>([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [jukeboxMode, setJukeboxMode] = useState(false);
  const [urlInput, setUrlInput] = useState('');
  const [resolvingUrl, setResolvingUrl] = useState(false);
  const [spotifyUrl, setSpotifyUrl] = useState('');
  const [importingSpotify, setImportingSpotify] = useState(false);

  // Queue & playback state
  const [queue, setQueue] = useState<Track[]>(CURATED_STATIONS[0].tracks);
  const [queueIndex, setQueueIndex] = useState<number>(0);
  const [shuffle, setShuffle] = useState(false);
  const [repeatMode, setRepeatMode] = useState<RepeatMode>('all');
  const [stageOpen, setStageOpen] = useState(true);
  const [playerError, setPlayerError] = useState<string | null>(null);
  const [statusToast, setStatusToast] = useState<{ text: string; isError?: boolean } | null>(null);

  // Persisted Firestore collections
  const [playlists, setPlaylists] = useState<Playlist[]>([]);
  const [likedTracks, setLikedTracks] = useState<LikedTrack[]>([]);
  const [historyItems, setHistoryItems] = useState<ListeningHistoryItem[]>([]);
  const [tamilFresh, setTamilFresh] = useState<Track[]>([]);
  const [sessionRecent, setSessionRecent] = useState<Track[]>([]);

  // Playlist modal
  const [modalOpen, setModalOpen] = useState(false);
  const [modalTrack, setModalTrack] = useState<Track | null>(null);

  const currentTrack = queue[queueIndex] || null;
  const likedSet = useMemo(() => new Set(likedTracks.map((t) => t.videoId)), [likedTracks]);
  const isEmbedded = typeof window !== 'undefined' && window.self !== window.top;

  useEffect(() => {
    normalizeLocalhostForAuth();
    fetch('/api/youtube/tamil-fresh')
      .then((r) => (r.ok ? r.json() : null))
      .then((d) => {
        if (d?.tracks?.length) setTamilFresh(d.tracks);
      })
      .catch(() => {});
  }, []);

  const showToast = useCallback((text: string, isError = false) => {
    setStatusToast({ text, isError });
  }, []);

  useEffect(() => {
    if (!statusToast) return;
    const t = window.setTimeout(() => setStatusToast(null), 4200);
    return () => window.clearTimeout(t);
  }, [statusToast]);

  // Auth listener + gated Firestore subscriptions
  useEffect(() => {
    let unsubPlaylists: (() => void) | null = null;
    let unsubLikes: (() => void) | null = null;
    let unsubHistory: (() => void) | null = null;

    const unsubAuth = onAuthStateChanged(auth, (nextUser) => {
      unsubPlaylists?.();
      unsubLikes?.();
      unsubHistory?.();
      unsubPlaylists = null;
      unsubLikes = null;
      unsubHistory = null;

      setUser(nextUser);
      setAuthLoading(false);

      if (!nextUser) {
        setPlaylists([]);
        setLikedTracks([]);
        setHistoryItems([]);
        return;
      }

      setAuthPopupNotice(null);

      const plQuery = query(collection(db, 'playlists'), where('ownerId', '==', nextUser.uid));
      unsubPlaylists = onSnapshot(
        plQuery,
        (snap) => {
          const rows: Playlist[] = snap.docs
            .map((d) => ({ id: d.id, ...(d.data() as Omit<Playlist, 'id'>) }))
            .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
          setPlaylists(rows);
        },
        (err) => handleFirestoreError(err, OperationType.LIST, 'playlists')
      );

      const likesQuery = query(collection(db, 'likedTracks'), where('ownerId', '==', nextUser.uid));
      unsubLikes = onSnapshot(
        likesQuery,
        (snap) => {
          const rows: LikedTrack[] = snap.docs
            .map((d) => ({ id: d.id, ...(d.data() as Omit<LikedTrack, 'id'>) }))
            .sort((a, b) => b.likedAt.localeCompare(a.likedAt));
          setLikedTracks(rows);
        },
        (err) => handleFirestoreError(err, OperationType.LIST, 'likedTracks')
      );

      const histQuery = query(
        collection(db, 'listeningHistory'),
        where('ownerId', '==', nextUser.uid)
      );
      unsubHistory = onSnapshot(
        histQuery,
        (snap) => {
          const rows: ListeningHistoryItem[] = snap.docs
            .map((d) => ({ id: d.id, ...(d.data() as Omit<ListeningHistoryItem, 'id'>) }))
            .sort((a, b) => b.lastPlayedAt.localeCompare(a.lastPlayedAt));
          setHistoryItems(rows);
        },
        (err) => handleFirestoreError(err, OperationType.LIST, 'listeningHistory')
      );
    });

    return () => {
      unsubAuth();
      unsubPlaylists?.();
      unsubLikes?.();
      unsubHistory?.();
    };
  }, []);

  const recordHistory = useCallback(async (track: Track) => {
    const activeUser = auth.currentUser;
    if (!activeUser) return;
    const docId = `${activeUser.uid}_${track.videoId}`;
    const existing = historyItems.find((h) => h.id === docId);
    const payload = {
      ownerId: activeUser.uid,
      videoId: track.videoId,
      title: track.title.slice(0, 200),
      artist: track.artist.slice(0, 120),
      thumbnail: track.thumbnail.slice(0, 500),
      duration: (track.duration || 'YT').slice(0, 20),
      playCount: (existing?.playCount || 0) + 1,
      lastPlayedAt: new Date().toISOString(),
    };
    try {
      await setDoc(doc(db, 'listeningHistory', docId), payload, { merge: true });
    } catch (err) {
      handleFirestoreError(err, OperationType.WRITE, `listeningHistory/${docId}`);
    }
  }, [historyItems]);

  const handleNext = useCallback(() => {
    if (queue.length === 0) return;
    setPlayerError(null);
    if (shuffle && queue.length > 1) {
      let nextIdx = Math.floor(Math.random() * queue.length);
      if (nextIdx === queueIndex) {
        nextIdx = (queueIndex + 1) % queue.length;
      }
      setQueueIndex(nextIdx);
      recordHistory(queue[nextIdx]);
      return;
    }
    if (queueIndex + 1 < queue.length) {
      const nextIdx = queueIndex + 1;
      setQueueIndex(nextIdx);
      recordHistory(queue[nextIdx]);
    } else if (repeatMode === 'all') {
      setQueueIndex(0);
      recordHistory(queue[0]);
    }
  }, [queue, queueIndex, shuffle, repeatMode, recordHistory]);

  const handlePrev = useCallback(() => {
    if (queue.length === 0) return;
    setPlayerError(null);
    const prevIdx = queueIndex > 0 ? queueIndex - 1 : queue.length - 1;
    setQueueIndex(prevIdx);
    recordHistory(queue[prevIdx]);
  }, [queue, queueIndex, recordHistory]);

  const player = useYouTubePlayer({
    containerId: 'yt-player-host',
    currentTrack,
    repeatMode,
    onTrackEnded: handleNext,
    onTrackError: (msg) => {
      setPlayerError(msg);
      showToast(msg, true);
    },
  });

  const playTrackNow = useCallback(
    (track: Track, newQueue?: Track[]) => {
      setPlayerError(null);
      if (newQueue && newQueue.length > 0) {
        const idx = newQueue.findIndex((t) => t.videoId === track.videoId);
        setQueue(newQueue);
        setQueueIndex(idx >= 0 ? idx : 0);
      } else {
        const existingIdx = queue.findIndex((t) => t.videoId === track.videoId);
        if (existingIdx >= 0) {
          setQueueIndex(existingIdx);
        } else {
          const nextQueue = [...queue];
          const insertIdx = nextQueue.length === 0 ? 0 : queueIndex + 1;
          nextQueue.splice(insertIdx, 0, track);
          setQueue(nextQueue);
          setQueueIndex(insertIdx);
        }
      }
      player.forcePlayVideo(track.videoId);
      setSessionRecent((prev) => [track, ...prev.filter((t) => t.videoId !== track.videoId)].slice(0, 12));
      recordHistory(track);
    },
    [queue, queueIndex, player, recordHistory]
  );

  const playStation = useCallback(
    (station: Station, shuffled = false) => {
      const list = shuffled
        ? [...station.tracks].sort(() => Math.random() - 0.5)
        : station.tracks;
      setShuffle(shuffled);
      setFeaturedStation(station);
      if (list.length > 0) {
        playTrackNow(list[0], list);
      }
    },
    [playTrackNow]
  );

  const addToQueue = useCallback(
    (track: Track) => {
      setQueue((prev) => [...prev, track]);
      showToast(`Added "${track.title}" to queue`);
    },
    [showToast]
  );

  const ensureSignedIn = useCallback(async (): Promise<User | null> => {
    if (auth.currentUser) return auth.currentUser;
    try {
      const signedInUser = await signInWithGoogle();
      setAuthPopupNotice(null);
      return signedInUser;
    } catch (err) {
      if (isPopupBlockedOrEmbeddedError(err) || isEmbedded) {
        setAuthPopupNotice(
          'Google Sign-In popup was blocked or opened in an embedded preview. Open Sonora in a full browser tab to sign in.'
        );
      } else {
        showToast(err instanceof Error ? err.message : 'Sign-in cancelled.', true);
      }
      return null;
    }
  }, [isEmbedded, showToast]);

  const handleToggleLike = useCallback(
    async (track: Track) => {
      const activeUser = await ensureSignedIn();
      if (!activeUser) return;
      const docId = `${activeUser.uid}_${track.videoId}`;
      const alreadyLiked = likedSet.has(track.videoId);
      try {
        if (alreadyLiked) {
          await deleteDoc(doc(db, 'likedTracks', docId));
          showToast(`Removed "${track.title}" from Liked Songs`);
        } else {
          await setDoc(doc(db, 'likedTracks', docId), {
            ownerId: activeUser.uid,
            videoId: track.videoId,
            title: track.title.slice(0, 200),
            artist: track.artist.slice(0, 120),
            thumbnail: track.thumbnail.slice(0, 500),
            duration: (track.duration || 'YT').slice(0, 20),
            likedAt: new Date().toISOString(),
          });
          showToast(`Saved "${track.title}" to Liked Songs`);
        }
      } catch (err) {
        handleFirestoreError(
          err,
          alreadyLiked ? OperationType.DELETE : OperationType.WRITE,
          `likedTracks/${docId}`
        );
      }
    },
    [ensureSignedIn, likedSet, showToast]
  );

  const openPlaylistModal = useCallback(
    async (track: Track | null) => {
      const activeUser = await ensureSignedIn();
      if (!activeUser) return;
      setModalTrack(track);
      setModalOpen(true);
    },
    [ensureSignedIn]
  );

  const handleCreatePlaylist = useCallback(
    async (title: string, description: string, initialTrack?: Track) => {
      const activeUser = await ensureSignedIn();
      if (!activeUser) return;
      const now = new Date().toISOString();
      const tracks = initialTrack
        ? [
            {
              videoId: initialTrack.videoId,
              title: initialTrack.title.slice(0, 200),
              artist: initialTrack.artist.slice(0, 120),
              thumbnail: initialTrack.thumbnail.slice(0, 500),
              duration: (initialTrack.duration || 'YT').slice(0, 20),
              addedAt: now,
            },
          ]
        : [];
      try {
        const ref = await addDoc(collection(db, 'playlists'), {
          ownerId: activeUser.uid,
          title: title.slice(0, 100),
          description: description.slice(0, 300),
          coverUrl: initialTrack?.thumbnail || '',
          tracks,
          createdAt: now,
          updatedAt: now,
        });
        setActivePlaylistId(ref.id);
        showToast(`Created playlist "${title}"`);
      } catch (err) {
        handleFirestoreError(err, OperationType.CREATE, 'playlists');
      }
    },
    [ensureSignedIn, showToast]
  );

  const handleAddTrackToPlaylist = useCallback(
    async (playlistId: string, track: Track) => {
      const pl = playlists.find((p) => p.id === playlistId);
      if (!pl) return;
      if (pl.tracks.length >= 100) {
        showToast('Playlist reached the 100-track limit.', true);
        return;
      }
      const nextTrack: Track = {
        videoId: track.videoId,
        title: track.title.slice(0, 200),
        artist: track.artist.slice(0, 120),
        thumbnail: track.thumbnail.slice(0, 500),
        duration: (track.duration || 'YT').slice(0, 20),
        addedAt: new Date().toISOString(),
      };
      const updatedTracks = [...pl.tracks, nextTrack];
      try {
        await updateDoc(doc(db, 'playlists', playlistId), {
          tracks: updatedTracks,
          coverUrl: pl.coverUrl || nextTrack.thumbnail,
          updatedAt: new Date().toISOString(),
        });
        showToast(`Added to "${pl.title}"`);
      } catch (err) {
        handleFirestoreError(err, OperationType.UPDATE, `playlists/${playlistId}`);
      }
    },
    [playlists, showToast]
  );

  const handleRemoveTrackFromPlaylist = useCallback(
    async (playlistId: string, videoId: string) => {
      const pl = playlists.find((p) => p.id === playlistId);
      if (!pl) return;
      const updatedTracks = pl.tracks.filter((t) => t.videoId !== videoId);
      try {
        await updateDoc(doc(db, 'playlists', playlistId), {
          tracks: updatedTracks,
          coverUrl: updatedTracks[0]?.thumbnail || '',
          updatedAt: new Date().toISOString(),
        });
        showToast('Track removed from playlist');
      } catch (err) {
        handleFirestoreError(err, OperationType.UPDATE, `playlists/${playlistId}`);
      }
    },
    [playlists, showToast]
  );

  const handleDeletePlaylist = useCallback(
    async (playlistId: string) => {
      try {
        await deleteDoc(doc(db, 'playlists', playlistId));
        if (activePlaylistId === playlistId) setActivePlaylistId(null);
        showToast('Playlist deleted');
      } catch (err) {
        handleFirestoreError(err, OperationType.DELETE, `playlists/${playlistId}`);
      }
    },
    [activePlaylistId, showToast]
  );

  const runSearch = useCallback(async (queryText: string, overrideJukebox?: boolean) => {
    const q = queryText.trim();
    if (!q) return;
    const useJukebox = overrideJukebox ?? jukeboxMode;
    setView('search');
    setSearching(true);
    setSearchError(null);
    try {
      const res = await fetch(
        `/api/youtube/search?q=${encodeURIComponent(q)}&jukebox=${useJukebox}`
      );
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.error || 'Search failed.');
      }
      setSearchResults(data.tracks || []);
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : 'Unable to search YouTube.');
    } finally {
      setSearching(false);
    }
  }, [jukeboxMode]);

  const handleResolveUrl = useCallback(
    async (e: React.FormEvent) => {
      e.preventDefault();
      const raw = urlInput.trim();
      if (!raw) return;
      setResolvingUrl(true);
      setSearchError(null);
      try {
        const res = await fetch(`/api/youtube/resolve?url=${encodeURIComponent(raw)}`);
        const data = await res.json();
        if (!res.ok) {
          throw new Error(data.error || 'Could not resolve YouTube URL.');
        }
        setUrlInput('');
        playTrackNow(data.track);
        showToast(`Playing "${data.track.title}"`);
      } catch (err) {
        showToast(err instanceof Error ? err.message : 'Invalid YouTube URL.', true);
      } finally {
        setResolvingUrl(false);
      }
    },
    [urlInput, playTrackNow, showToast]
  );

  const handleImportSpotify = useCallback(
    async (e: React.FormEvent) => {
      e.preventDefault();
      const raw = spotifyUrl.trim();
      if (!raw) return;
      const activeUser = await ensureSignedIn();
      if (!activeUser) return;
      setImportingSpotify(true);
      try {
        const res = await fetch(`/api/spotify/import?url=${encodeURIComponent(raw)}`);
        const data = await res.json();
        if (!res.ok) {
          throw new Error(data.error || 'Could not import Spotify playlist.');
        }
        const now = new Date().toISOString();
        const tracks = (data.tracks || []).slice(0, 100).map((t: Track) => ({
          videoId: t.videoId,
          title: String(t.title || 'Track').slice(0, 200),
          artist: String(t.artist || 'YouTube').slice(0, 120),
          thumbnail: String(t.thumbnail || '').slice(0, 500),
          duration: String(t.duration || 'YT').slice(0, 20),
          addedAt: now,
        }));
        const ref = await addDoc(collection(db, 'playlists'), {
          ownerId: activeUser.uid,
          title: String(data.title || 'Imported Spotify Playlist').slice(0, 100),
          description: `Imported ${tracks.length} tracks from Spotify`,
          coverUrl: tracks[0]?.thumbnail || '',
          tracks,
          createdAt: now,
          updatedAt: now,
        });
        setSpotifyUrl('');
        setLibraryTab('playlists');
        setActivePlaylistId(ref.id);
        showToast(`Imported "${data.title}" (${tracks.length} songs)`);
      } catch (err) {
        showToast(err instanceof Error ? err.message : 'Spotify import failed.', true);
      } finally {
        setImportingSpotify(false);
      }
    },
    [spotifyUrl, ensureSignedIn, showToast]
  );

  const visibleStations = useMemo(() => {
    if (selectedMood === 'All') return CURATED_STATIONS;
    return CURATED_STATIONS.filter((s) => s.mood === selectedMood);
  }, [selectedMood]);

  const activePlaylist = useMemo(
    () => playlists.find((p) => p.id === activePlaylistId) || null,
    [playlists, activePlaylistId]
  );

  return (
    <div className={`app-shell ${stageOpen ? '' : 'stage-hidden'}`}>
      {/* Left Navigation Sidebar */}
      <aside className={`sidebar ${mobileMenuOpen ? 'mobile-open' : ''}`}>
        <div className="brand-row">
          <div className="brand-lockup">
            <div className="brand-mark">
              <Disc3 size={18} />
            </div>
            <span className="brand-name">Auromax</span>
          </div>
          <button
            type="button"
            className="icon-btn mobile-only-close"
            onClick={() => setMobileMenuOpen(false)}
            aria-label="Close navigation"
          >
            <X size={16} />
          </button>
        </div>

        <nav className="nav-group" aria-label="Primary">
          <button
            type="button"
            className={`nav-btn ${view === 'discover' ? 'active' : ''}`}
            onClick={() => {
              setView('discover');
              setMobileMenuOpen(false);
            }}
          >
            <Compass size={17} />
            <span>Discover</span>
          </button>
          <button
            type="button"
            className={`nav-btn ${view === 'search' ? 'active' : ''}`}
            onClick={() => {
              setView('search');
              setMobileMenuOpen(false);
            }}
          >
            <Search size={17} />
            <span>Search YouTube</span>
          </button>
          <button
            type="button"
            className={`nav-btn ${view === 'library' ? 'active' : ''}`}
            onClick={() => {
              setView('library');
              setActivePlaylistId(null);
              setMobileMenuOpen(false);
            }}
          >
            <Heart size={17} />
            <span>Library</span>
          </button>
          <button
            type="button"
            className={`nav-btn ${view === 'history' ? 'active' : ''}`}
            onClick={() => {
              setView('history');
              setMobileMenuOpen(false);
            }}
          >
            <Clock size={17} />
            <span>History</span>
          </button>
        </nav>

        <div className="sidebar-section">
          <div className="sidebar-section-header">
            <span>Playlists</span>
            <button
              type="button"
              className="icon-btn"
              onClick={() => openPlaylistModal(null)}
              title="New playlist"
              aria-label="Create new playlist"
            >
              <Plus size={14} />
            </button>
          </div>

          <div className="sidebar-playlists">
            {playlists.length === 0 ? (
              <p className="sidebar-empty-note">
                {user
                  ? 'No playlists yet. Click + to build your first mix.'
                  : 'Sign in with Google to save custom playlists and liked tracks.'}
              </p>
            ) : (
              playlists.map((pl) => (
                <button
                  key={pl.id}
                  type="button"
                  className={`sidebar-pl-btn ${
                    view === 'library' && activePlaylistId === pl.id ? 'active' : ''
                  }`}
                  onClick={() => {
                    setView('library');
                    setLibraryTab('playlists');
                    setActivePlaylistId(pl.id);
                    setMobileMenuOpen(false);
                  }}
                >
                  <span className="sidebar-pl-name">{pl.title}</span>
                  <span className="sidebar-pl-count">{pl.tracks.length}</span>
                </button>
              ))
            )}
          </div>
        </div>

        <a
          href="/auromax.apk"
          download="Auromax.apk"
          className="btn-secondary"
          style={{ justifyContent: 'center', borderRadius: 10 }}
        >
          <Smartphone size={15} />
          <span>Get Auromax APK</span>
        </a>

        <div className="auth-card">
          {authLoading ? (
            <span className="sidebar-empty-note">Checking session...</span>
          ) : user ? (
            <div className="auth-user-row">
              {user.photoURL ? (
                <img src={user.photoURL} alt={user.displayName || 'User'} className="auth-avatar" />
              ) : (
                <div className="auth-avatar" />
              )}
              <div className="auth-user-meta">
                <div className="auth-user-name">{user.displayName || 'Listener'}</div>
                <div className="auth-user-email">{user.email}</div>
              </div>
              <button
                type="button"
                className="icon-btn"
                onClick={() => signOutUser()}
                title="Sign out"
                aria-label="Sign out"
              >
                <LogOut size={15} />
              </button>
            </div>
          ) : (
            <>
              <button type="button" className="google-btn" onClick={() => ensureSignedIn()}>
                <span>Sign in with Google</span>
              </button>
              {(isEmbedded || authPopupNotice) && (
                <a
                  href={getStandaloneUrl()}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="browser-signin-link"
                >
                  Open in Browser to Sign In <ExternalLink size={12} />
                </a>
              )}
            </>
          )}
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="main-viewport">
        <header className="topbar">
          <button
            type="button"
            className="mobile-menu-btn"
            onClick={() => setMobileMenuOpen(true)}
            aria-label="Open menu"
          >
            <Menu size={18} />
          </button>

          <form
            className="search-form"
            onSubmit={(e) => {
              e.preventDefault();
              runSearch(searchInput);
            }}
          >
            <Search size={17} className="search-icon" />
            <input
              type="text"
              className="search-input"
              placeholder="Search YouTube songs, live sets, artists, or paste a YouTube URL..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
            <button type="submit" className="search-submit-btn" disabled={searching}>
              {searching ? 'Searching...' : 'Search'}
            </button>
          </form>
        </header>

        {authPopupNotice && (
          <div className="toast-banner" role="alert">
            <span>{authPopupNotice}</span>
            <a
              href={getStandaloneUrl()}
              target="_blank"
              rel="noopener noreferrer"
              className="yt-external-link"
            >
              Open in Browser to Sign In <ExternalLink size={13} />
            </a>
          </div>
        )}

        {statusToast && (
          <div className={`toast-banner ${statusToast.isError ? 'error' : ''}`} role="status">
            <span>{statusToast.text}</span>
            <button
              type="button"
              className="icon-btn"
              onClick={() => setStatusToast(null)}
              aria-label="Dismiss notification"
            >
              <X size={14} />
            </button>
          </div>
        )}

        {view === 'discover' && (
          <>
            <section className="hero-station">
              <div className="hero-art-wrap">
                <img
                  src={featuredStation.tracks[0]?.thumbnail}
                  alt={featuredStation.name}
                  className="hero-art"
                />
              </div>
              <div>
                <div className="hero-eyebrow">
                  <span>Station</span>
                  <span>/</span>
                  <span>{featuredStation.mood}</span>
                </div>
                <h1 className="hero-title">{featuredStation.name}</h1>
                <p className="hero-tagline">{featuredStation.tagline}</p>
                <div className="hero-actions">
                  <button
                    type="button"
                    className="btn-primary"
                    onClick={() => playStation(featuredStation, false)}
                  >
                    <Play size={16} fill="currentColor" />
                    <span>Play Station</span>
                  </button>
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={() => playStation(featuredStation, true)}
                  >
                    <Shuffle size={15} />
                    <span>Shuffle Mix</span>
                  </button>
                </div>
              </div>
            </section>

            {(historyItems.length > 0 || sessionRecent.length > 0) && (
              <section>
                <div className="section-head" style={{ marginBottom: 10 }}>
                  <h2>Recently Played</h2>
                  <span className="section-sub">Your recent Tamil singles</span>
                </div>
                <div className="tracklist">
                  {(historyItems.length > 0 ? historyItems : sessionRecent)
                    .slice(0, 5)
                    .map((track, idx) => (
                      <TrackRow
                        key={`recent-${track.videoId}`}
                        track={track}
                        index={idx}
                        isCurrent={currentTrack?.videoId === track.videoId}
                        isPlaying={player.isPlaying}
                        isLiked={likedSet.has(track.videoId)}
                        onPlay={(t) =>
                          playTrackNow(
                            t,
                            historyItems.length > 0 ? historyItems : sessionRecent
                          )
                        }
                        onQueue={addToQueue}
                        onToggleLike={handleToggleLike}
                        onAddToPlaylist={openPlaylistModal}
                      />
                    ))}
                </div>
              </section>
            )}

            {tamilFresh.length > 0 && (
              <section>
                <div className="section-head" style={{ marginBottom: 10 }}>
                  <h2>New Tamil Songs</h2>
                  <span className="section-sub">Single tracks only — no jukeboxes</span>
                </div>
                <div className="tracklist">
                  {tamilFresh.slice(0, 8).map((track, idx) => (
                    <TrackRow
                      key={`fresh-${track.videoId}`}
                      track={track}
                      index={idx}
                      isCurrent={currentTrack?.videoId === track.videoId}
                      isPlaying={player.isPlaying}
                      isLiked={likedSet.has(track.videoId)}
                      onPlay={(t) => playTrackNow(t, tamilFresh)}
                      onQueue={addToQueue}
                      onToggleLike={handleToggleLike}
                      onAddToPlaylist={openPlaylistModal}
                    />
                  ))}
                </div>
              </section>
            )}

            <div className="mood-strip" role="tablist" aria-label="Filter stations by mood">
              {MOODS.map((mood) => (
                <button
                  key={mood}
                  type="button"
                  role="tab"
                  aria-selected={selectedMood === mood}
                  className={`mood-chip ${selectedMood === mood ? 'active' : ''}`}
                  onClick={() => setSelectedMood(mood)}
                >
                  {mood}
                </button>
              ))}
            </div>

            <section>
              <div className="section-head" style={{ marginBottom: 12 }}>
                <h2>Tamil Collections</h2>
                <span className="section-sub">{visibleStations.length} single-track mixes</span>
              </div>
              <div className="station-grid">
                {visibleStations.map((st) => (
                  <button
                    key={st.id}
                    type="button"
                    className={`station-card ${featuredStation.id === st.id ? 'selected' : ''}`}
                    onClick={() => setFeaturedStation(st)}
                  >
                    <div className="station-cover-wrap">
                      <img src={st.tracks[0]?.thumbnail} alt={st.name} className="station-cover" />
                      <span className="station-mood-tag">{st.mood}</span>
                    </div>
                    <div className="station-name">{st.name}</div>
                    <div className="station-desc">{st.tagline}</div>
                  </button>
                ))}
              </div>
            </section>

            <section>
              <div className="section-head" style={{ marginBottom: 10 }}>
                <h2>{featuredStation.name} — Tracklist</h2>
                <span className="section-sub">{featuredStation.tracks.length} tracks</span>
              </div>
              <div className="tracklist">
                {featuredStation.tracks.map((track, idx) => (
                  <TrackRow
                    key={track.videoId}
                    track={track}
                    index={idx}
                    isCurrent={currentTrack?.videoId === track.videoId}
                    isPlaying={player.isPlaying}
                    isLiked={likedSet.has(track.videoId)}
                    onPlay={(t) => playTrackNow(t, featuredStation.tracks)}
                    onQueue={addToQueue}
                    onToggleLike={handleToggleLike}
                    onAddToPlaylist={openPlaylistModal}
                  />
                ))}
              </div>
            </section>
          </>
        )}

        {view === 'search' && (
          <>
            <div className="view-header">
              <h1 className="view-title">Search YouTube Music</h1>
              <button
                type="button"
                className={`mood-chip ${jukeboxMode ? 'active' : ''}`}
                onClick={() => {
                  const next = !jukeboxMode;
                  setJukeboxMode(next);
                  if (searchInput.trim()) {
                    runSearch(searchInput, next);
                  }
                }}
              >
                {jukeboxMode ? 'Jukebox Mode: ON' : 'Jukebox Mode: OFF (Singles)'}
              </button>
            </div>

            <form className="paste-url-bar" onSubmit={handleResolveUrl}>
              <input
                type="text"
                className="text-input"
                placeholder="Paste any YouTube URL or 11-char ID (e.g. https://youtu.be/jfKfPfyJRdk)"
                value={urlInput}
                onChange={(e) => setUrlInput(e.target.value)}
              />
              <button type="submit" className="btn-secondary" disabled={resolvingUrl}>
                <Link2 size={15} />
                <span>{resolvingUrl ? 'Loading...' : 'Play Link'}</span>
              </button>
            </form>

            <div className="quick-queries">
              {SEARCH_SUGGESTIONS.map((term) => (
                <button
                  key={term}
                  type="button"
                  className="mood-chip"
                  onClick={() => {
                    setSearchInput(term);
                    runSearch(term);
                  }}
                >
                  {term}
                </button>
              ))}
            </div>

            {searchError && (
              <div className="toast-banner error" role="alert">
                <span>{searchError}</span>
              </div>
            )}

            {searching ? (
              <div className="empty-state-card">
                <h3>Searching YouTube...</h3>
                <p>Fetching playable music videos and live sessions.</p>
              </div>
            ) : searchResults.length > 0 ? (
              <div className="tracklist">
                {searchResults.map((track, idx) => (
                  <TrackRow
                    key={track.videoId}
                    track={track}
                    index={idx}
                    isCurrent={currentTrack?.videoId === track.videoId}
                    isPlaying={player.isPlaying}
                    isLiked={likedSet.has(track.videoId)}
                    onPlay={(t) => playTrackNow(t, searchResults)}
                    onQueue={addToQueue}
                    onToggleLike={handleToggleLike}
                    onAddToPlaylist={openPlaylistModal}
                  />
                ))}
              </div>
            ) : (
              <div className="empty-state-card">
                <h3>Find any song, album, or live session</h3>
                <p>
                  Enter an artist or track above, tap a quick suggestion, or paste any YouTube
                  watch link to stream it in your studio queue.
                </p>
              </div>
            )}
          </>
        )}

        {view === 'library' && (
          <>
            <div className="view-header">
              <h1 className="view-title">Your Library</h1>
              <div className="library-tabs">
                <button
                  type="button"
                  className={`mood-chip ${libraryTab === 'liked' && !activePlaylist ? 'active' : ''}`}
                  onClick={() => {
                    setLibraryTab('liked');
                    setActivePlaylistId(null);
                  }}
                >
                  Liked Songs ({likedTracks.length})
                </button>
                <button
                  type="button"
                  className={`mood-chip ${
                    libraryTab === 'playlists' || activePlaylist ? 'active' : ''
                  }`}
                  onClick={() => {
                    setLibraryTab('playlists');
                    setActivePlaylistId(null);
                  }}
                >
                  Playlists ({playlists.length})
                </button>
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => openPlaylistModal(null)}
                >
                  <Plus size={15} />
                  <span>New Playlist</span>
                </button>
              </div>
            </div>

            {!user ? (
              <div className="empty-state-card">
                <h3>Sign in to sync your Liked Songs and Playlists</h3>
                <p>
                  Your saved YouTube tracks and custom playlists stay tied to your Google account
                  across sessions.
                </p>
                <button type="button" className="google-btn compact" onClick={() => ensureSignedIn()}>
                  Sign in with Google
                </button>
                {isEmbedded && (
                  <a
                    href={getStandaloneUrl()}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="browser-signin-link"
                  >
                    Open in Browser to Sign In <ExternalLink size={12} />
                  </a>
                )}
              </div>
            ) : (
              <>
                <form className="paste-url-bar" onSubmit={handleImportSpotify}>
                  <input
                    type="text"
                    className="text-input"
                    placeholder="Import public Spotify playlist URL (https://open.spotify.com/playlist/...)"
                    value={spotifyUrl}
                    onChange={(e) => setSpotifyUrl(e.target.value)}
                  />
                  <button type="submit" className="btn-secondary" disabled={importingSpotify}>
                    <ListMusic size={15} />
                    <span>{importingSpotify ? 'Importing...' : 'Import Spotify'}</span>
                  </button>
                </form>
              </>
            )}
            {user && (activePlaylist ? (
              <section>
                <div className="hero-station" style={{ marginBottom: 18 }}>
                  <div className="hero-art-wrap">
                    {activePlaylist.coverUrl ? (
                      <img
                        src={activePlaylist.coverUrl}
                        alt={activePlaylist.title}
                        className="hero-art"
                      />
                    ) : (
                      <div
                        style={{
                          width: '100%',
                          height: '100%',
                          display: 'grid',
                          placeItems: 'center',
                          background: '#19191f',
                        }}
                      >
                        <ListMusic size={42} />
                      </div>
                    )}
                  </div>
                  <div>
                    <div className="hero-eyebrow">Playlist</div>
                    <h2 className="hero-title">{activePlaylist.title}</h2>
                    {activePlaylist.description && (
                      <p className="hero-tagline">{activePlaylist.description}</p>
                    )}
                    <div className="hero-actions">
                      <button
                        type="button"
                        className="btn-primary"
                        disabled={activePlaylist.tracks.length === 0}
                        onClick={() =>
                          activePlaylist.tracks[0] &&
                          playTrackNow(activePlaylist.tracks[0], activePlaylist.tracks)
                        }
                      >
                        <Play size={16} fill="currentColor" />
                        <span>Play All</span>
                      </button>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => setActivePlaylistId(null)}
                      >
                        Back to Playlists
                      </button>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => handleDeletePlaylist(activePlaylist.id)}
                      >
                        <Trash2 size={14} />
                        <span>Delete</span>
                      </button>
                    </div>
                  </div>
                </div>

                {activePlaylist.tracks.length === 0 ? (
                  <div className="empty-state-card">
                    <h3>This playlist is empty</h3>
                    <p>Use the + button on any track in Discover or Search to add songs here.</p>
                  </div>
                ) : (
                  <div className="tracklist">
                    {activePlaylist.tracks.map((track, idx) => (
                      <TrackRow
                        key={`${track.videoId}-${idx}`}
                        track={track}
                        index={idx}
                        isCurrent={currentTrack?.videoId === track.videoId}
                        isPlaying={player.isPlaying}
                        isLiked={likedSet.has(track.videoId)}
                        onPlay={(t) => playTrackNow(t, activePlaylist.tracks)}
                        onQueue={addToQueue}
                        onToggleLike={handleToggleLike}
                        onAddToPlaylist={openPlaylistModal}
                        onRemove={() =>
                          handleRemoveTrackFromPlaylist(activePlaylist.id, track.videoId)
                        }
                      />
                    ))}
                  </div>
                )}
              </section>
            ) : libraryTab === 'liked' ? (
              likedTracks.length === 0 ? (
                <div className="empty-state-card">
                  <h3>No liked songs yet</h3>
                  <p>Tap the heart icon on any track while listening to build your favorites.</p>
                </div>
              ) : (
                <div className="tracklist">
                  {likedTracks.map((track, idx) => (
                    <TrackRow
                      key={track.id}
                      track={track}
                      index={idx}
                      isCurrent={currentTrack?.videoId === track.videoId}
                      isPlaying={player.isPlaying}
                      isLiked={true}
                      onPlay={(t) => playTrackNow(t, likedTracks)}
                      onQueue={addToQueue}
                      onToggleLike={handleToggleLike}
                      onAddToPlaylist={openPlaylistModal}
                    />
                  ))}
                </div>
              )
            ) : playlists.length === 0 ? (
              <div className="empty-state-card">
                <h3>No playlists created yet</h3>
                <p>Create custom collections from Discover, Search, or the New Playlist button.</p>
              </div>
            ) : (
              <div className="playlist-cards-grid">
                {playlists.map((pl) => (
                  <div key={pl.id} className="playlist-card">
                    <button
                      type="button"
                      className="playlist-card-cover"
                      onClick={() => setActivePlaylistId(pl.id)}
                    >
                      {pl.coverUrl ? (
                        <img src={pl.coverUrl} alt={pl.title} />
                      ) : (
                        <ListMusic size={28} />
                      )}
                    </button>
                    <div>
                      <div className="station-name">{pl.title}</div>
                      <div className="station-desc">{pl.tracks.length} tracks</div>
                    </div>
                    <div className="playlist-card-actions">
                      <button
                        type="button"
                        className="btn-secondary"
                        style={{ padding: '6px 12px', fontSize: '0.78rem' }}
                        onClick={() => setActivePlaylistId(pl.id)}
                      >
                        Open
                      </button>
                      <button
                        type="button"
                        className="icon-btn danger"
                        onClick={() => handleDeletePlaylist(pl.id)}
                        title="Delete playlist"
                        aria-label={`Delete ${pl.title}`}
                      >
                        <Trash2 size={15} />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            ))}
          </>
        )}

        {view === 'history' && (
          <>
            <div className="view-header">
              <h1 className="view-title">Listening History</h1>
            </div>
            {!user ? (
              <div className="empty-state-card">
                <h3>Sign in to track your recently played YouTube music</h3>
                <p>Every song you play while signed in appears here with quick replay.</p>
                <button type="button" className="google-btn compact" onClick={() => ensureSignedIn()}>
                  Sign in with Google
                </button>
              </div>
            ) : historyItems.length === 0 ? (
              <div className="empty-state-card">
                <h3>No listening history yet</h3>
                <p>Start playing any station or search result to see your recent tracks.</p>
              </div>
            ) : (
              <div className="tracklist">
                {historyItems.map((item, idx) => (
                  <TrackRow
                    key={item.id}
                    track={item}
                    index={idx}
                    isCurrent={currentTrack?.videoId === item.videoId}
                    isPlaying={player.isPlaying}
                    isLiked={likedSet.has(item.videoId)}
                    onPlay={(t) => playTrackNow(t, historyItems)}
                    onQueue={addToQueue}
                    onToggleLike={handleToggleLike}
                    onAddToPlaylist={openPlaylistModal}
                  />
                ))}
              </div>
            )}
          </>
        )}
      </main>

      {/* Right Stage & Up Next Queue */}
      <StageDrawer
        isOpen={stageOpen}
        currentTrack={currentTrack}
        queue={queue}
        queueIndex={queueIndex}
        isPlaying={player.isPlaying}
        playerError={playerError}
        onClose={() => setStageOpen(false)}
        onSelectQueueIndex={(idx) => {
          setPlayerError(null);
          setQueueIndex(idx);
          if (queue[idx]) {
            player.forcePlayVideo(queue[idx].videoId);
            recordHistory(queue[idx]);
          }
        }}
        onRemoveFromQueue={(idx) => {
          setQueue((prev) => prev.filter((_, i) => i !== idx));
          if (idx < queueIndex) setQueueIndex((q) => Math.max(0, q - 1));
        }}
        onClearQueue={() => {
          setQueue([]);
          setQueueIndex(0);
        }}
      />

      {/* Bottom Studio Playback Console */}
      <PlayerBar
        currentTrack={currentTrack}
        isPlaying={player.isPlaying}
        isBuffering={player.isBuffering}
        currentTime={player.currentTime}
        duration={player.duration}
        volume={player.volume}
        isMuted={player.isMuted}
        shuffle={shuffle}
        repeatMode={repeatMode}
        playbackRate={player.playbackRate}
        isLiked={currentTrack ? likedSet.has(currentTrack.videoId) : false}
        stageOpen={stageOpen}
        queueCount={queue.length}
        onTogglePlay={player.togglePlay}
        onPrev={handlePrev}
        onNext={handleNext}
        onSeek={player.seekTo}
        onVolumeChange={player.setVolume}
        onToggleMute={player.toggleMute}
        onToggleShuffle={() => setShuffle((s) => !s)}
        onCycleRepeat={() =>
          setRepeatMode((m) => (m === 'off' ? 'all' : m === 'all' ? 'one' : 'off'))
        }
        onChangeSpeed={player.setPlaybackRate}
        onToggleLike={() => currentTrack && handleToggleLike(currentTrack)}
        onAddToPlaylist={() => currentTrack && openPlaylistModal(currentTrack)}
        onToggleStage={() => setStageOpen((o) => !o)}
      />

      <PlaylistModal
        track={modalTrack}
        playlists={playlists}
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        onCreatePlaylist={handleCreatePlaylist}
        onAddTrackToPlaylist={handleAddTrackToPlaylist}
      />
    </div>
  );
}
