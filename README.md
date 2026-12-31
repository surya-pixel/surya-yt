# surya-yt

A YouTube-powered Tamil music web studio and native Jetpack Compose Android app featuring single-track Tamil discovery (no jukeboxes), live YouTube search, URL import, background playback, and audio quality selection.

## Live Web App & APK Download
- **Web App:** https://surya-yt-music.cloud.run
- **Latest Android APK:** Available in [GitHub Releases](https://github.com/surya-pixel/surya-yt/releases) and at https://surya-yt-music.cloud.run/surya-yt.apk

## Features
- **Tamil Songs Homepage:** Newly Released Tamil Songs, Recently Played tracking, and single-track Tamil collections (*New Tamil Hits*, *Anirudh & Mass*, *A.R. Rahman Classics*, *Yuvan Vibes*), automatically filtering out jukeboxes and multi-hour compilations.
- **Native Android App (`android-app/`):**
  - Jetpack Compose + Material 3 cyber-obsidian UI with orbital spectrum visualizer, spinning vinyl sleeve, and interactive waveform seek bar.
  - Background media playback via `SuryaPlaybackService` (`MediaSessionCompat` lock-screen and notification controls).
  - Selectable stream/audio quality (`AUTO`, `HIGH`, `MED`, `SAVER`) and playback speed (`0.75x`–`1.5x`).
  - Persistent on-device Liked Songs, Playlists, and Recently Played history.
- **Web Studio (`src/`, `server.js`):**
  - Express API backend (`/api/youtube/search`, `/api/youtube/resolve`, `/api/youtube/tamil-fresh`) + React/Vite frontend.
  - Google Sign-In + Firestore sync for personal playlists, liked tracks, and listening history.

## Running Locally

### Web App
```bash
npm install
npm run build
npm start
```

### Android APK
Create `android-app/local.properties` pointing to your Android SDK (`sdk.dir=/path/to/android-sdk`) and configure release signing in `android-app/app/build.gradle.kts`, then run:
```bash
cd android-app
gradle assembleRelease
```
