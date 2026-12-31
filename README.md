# Auromax

A YouTube-powered Tamil music web studio and native Jetpack Compose Android app featuring 5 curated single-track Tamil playlists, live YouTube search with Jukebox toggle, Spotify playlist import, background playback with notification seekbar, and audio quality selection.

## Live Web App & APK Download
- **Web App:** https://surya-yt-music.cloud.run
- **Latest Android APK (Auromax v1.3.0):** Available in [GitHub Releases](https://github.com/surya-pixel/surya-yt/releases) and at https://surya-yt-music.cloud.run/auromax.apk

## Features
- **5 Side-by-Side Tamil Playlists on Home:** *New Tamil Hits*, *Tamil Romantic Latest*, *Tamil Energetic & Kuthu*, *A.R. Rahman Classics*, and *Yuvan Vibes* — single songs only (no jukeboxes).
- **Spotify Playlist Import:** Paste any public Spotify playlist URL to automatically match tracks to playable YouTube singles and save them into your Auromax library.
- **Native Android App (`android-app/`):**
  - Jetpack Compose + Material 3 cyber-obsidian UI with orbital spectrum visualizer, spinning vinyl sleeve, and waveform seek bar.
  - Background media playback via `SuryaPlaybackService` (`MediaSessionCompat` lock-screen & notification controls with album artwork, live playing time, song duration, and seekbar).
  - Selectable stream/audio quality (`AUTO`, `HIGH`, `MED`, `SAVER`), playback speed (`0.75x`–`1.5x`), and persisted **Jukebox Mode ON/OFF** search filter.
  - On-device Liked Songs, Playlists, and Song Played History.
