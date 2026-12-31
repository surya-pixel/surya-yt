import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
app.use(express.json());

const PORT = Number(process.env.PORT || 8080);
const HOST = process.env.K_SERVICE ? '0.0.0.0' : '127.0.0.1';

const YT_ID_REGEX = /^[a-zA-Z0-9_-]{11}$/;

function extractYouTubeId(input) {
  if (!input || typeof input !== 'string') return null;
  const trimmed = input.trim();
  if (YT_ID_REGEX.test(trimmed)) return trimmed;

  try {
    const parsed = new URL(trimmed);
    const host = parsed.hostname.replace(/^www\./, '').toLowerCase();
    if (host === 'youtu.be') {
      const seg = parsed.pathname.split('/').filter(Boolean)[0];
      return seg && YT_ID_REGEX.test(seg) ? seg : null;
    }
    if (
      host === 'youtube.com' ||
      host === 'm.youtube.com' ||
      host === 'music.youtube.com' ||
      host === 'youtube-nocookie.com'
    ) {
      const v = parsed.searchParams.get('v');
      if (v && YT_ID_REGEX.test(v)) return v;
      const parts = parsed.pathname.split('/').filter(Boolean);
      if (parts.length >= 2 && ['embed', 'shorts', 'live', 'v'].includes(parts[0])) {
        return YT_ID_REGEX.test(parts[1]) ? parts[1] : null;
      }
    }
  } catch {
    return null;
  }
  return null;
}

function collectVideoRenderers(node, out = []) {
  if (!node || typeof node !== 'object') return out;
  if (Array.isArray(node)) {
    for (const item of node) {
      collectVideoRenderers(item, out);
      if (out.length >= 50) break;
    }
    return out;
  }
  if (node.videoRenderer && node.videoRenderer.videoId) {
    out.push(node.videoRenderer);
    return out;
  }
  for (const key of Object.keys(node)) {
    collectVideoRenderers(node[key], out);
    if (out.length >= 50) break;
  }
  return out;
}

function mapVideoRenderer(v) {
  const videoId = v.videoId;
  if (!YT_ID_REGEX.test(videoId)) return null;

  const title = (v.title?.runs || []).map((r) => r.text).join('').trim();
  const artist =
    (v.ownerText?.runs || []).map((r) => r.text).join('').trim() ||
    (v.longBylineText?.runs || []).map((r) => r.text).join('').trim() ||
    'YouTube';

  const duration =
    v.lengthText?.simpleText ||
    v.thumbnailOverlays?.find((o) => o.thumbnailOverlayTimeStatusRenderer)
      ?.thumbnailOverlayTimeStatusRenderer?.text?.simpleText ||
    'LIVE';

  const thumbs = v.thumbnail?.thumbnails || [];
  const thumbnail =
    thumbs[thumbs.length - 1]?.url || `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`;

  const viewCount = v.shortViewCountText?.simpleText || v.viewCountText?.simpleText || '';

  if (!title) return null;
  return {
    videoId,
    title: title.slice(0, 200),
    artist: artist.slice(0, 120),
    thumbnail: thumbnail.startsWith('http')
      ? thumbnail
      : `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`,
    duration: String(duration).slice(0, 20),
    viewCount: String(viewCount).slice(0, 40),
  };
}

app.get('/api/health', (_req, res) => {
  res.json({ status: 'ok', service: 'surya-yt' });
});

app.get('/api/youtube/resolve', async (req, res) => {
  const raw = String(req.query.url || '').trim();
  const videoId = extractYouTubeId(raw);
  if (!videoId) {
    return res.status(400).json({
      error: 'Please enter a valid YouTube video URL or 11-character video ID.',
    });
  }

  try {
    const oembedUrl = `https://www.youtube.com/oembed?url=${encodeURIComponent(
      `https://www.youtube.com/watch?v=${videoId}`
    )}&format=json`;
    const response = await fetch(oembedUrl);
    if (!response.ok) {
      return res.status(404).json({
        error: 'This YouTube video could not be found or does not allow embedding.',
      });
    }
    const data = await response.json();
    return res.json({
      track: {
        videoId,
        title: String(data.title || 'YouTube Track').slice(0, 200),
        artist: String(data.author_name || 'YouTube').slice(0, 120),
        thumbnail: `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`,
        duration: 'YT',
      },
    });
  } catch (err) {
    return res.status(502).json({
      error: `Failed to resolve YouTube metadata: ${err instanceof Error ? err.message : 'Network error'}`,
    });
  }
});

app.get('/api/youtube/search', async (req, res) => {
  const q = String(req.query.q || '').trim();
  if (!q) {
    return res.status(400).json({ error: 'Search query is required.' });
  }

  // If user directly pasted a YouTube URL or ID into the search box, resolve it immediately
  const directId = extractYouTubeId(q);
  if (directId) {
    try {
      const oembedUrl = `https://www.youtube.com/oembed?url=${encodeURIComponent(
        `https://www.youtube.com/watch?v=${directId}`
      )}&format=json`;
      const r = await fetch(oembedUrl);
      if (r.ok) {
        const d = await r.json();
        return res.json({
          source: 'oembed',
          tracks: [
            {
              videoId: directId,
              title: String(d.title || 'YouTube Track').slice(0, 200),
              artist: String(d.author_name || 'YouTube').slice(0, 120),
              thumbnail: `https://i.ytimg.com/vi/${directId}/hqdefault.jpg`,
              duration: 'YT',
            },
          ],
        });
      }
    } catch {
      // fall through to search
    }
  }

  // Optional official YouTube Data API v3 when YOUTUBE_API_KEY is present
  if (process.env.YOUTUBE_API_KEY) {
    try {
      const apiUrl = `https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&videoEmbeddable=true&videoCategoryId=10&maxResults=18&q=${encodeURIComponent(
        q
      )}&key=${encodeURIComponent(process.env.YOUTUBE_API_KEY)}`;
      const apiRes = await fetch(apiUrl);
      if (apiRes.ok) {
        const payload = await apiRes.json();
        const tracks = (payload.items || [])
          .filter((item) => item?.id?.videoId)
          .map((item) => ({
            videoId: item.id.videoId,
            title: String(item.snippet?.title || 'Untitled').slice(0, 200),
            artist: String(item.snippet?.channelTitle || 'YouTube').slice(0, 120),
            thumbnail:
              item.snippet?.thumbnails?.high?.url ||
              `https://i.ytimg.com/vi/${item.id.videoId}/hqdefault.jpg`,
            duration: 'MUSIC',
          }));
        return res.json({ source: 'youtube-data-api', tracks });
      }
    } catch {
      // fall through to YouTube web search extraction
    }
  }

  try {
    const allowJukebox = String(req.query.jukebox || 'false').toLowerCase() === 'true';
    const searchQuery =
      q.toLowerCase().includes('music') ||
      q.toLowerCase().includes('song') ||
      q.toLowerCase().includes('audio')
        ? q
        : allowJukebox
          ? `${q} music`
          : `${q} official video song`;
    const ytUrl = `https://www.youtube.com/results?search_query=${encodeURIComponent(searchQuery)}`;
    const ytRes = await fetch(ytUrl, {
      headers: {
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36',
        'Accept-Language': 'en-US,en;q=0.9',
      },
    });

    if (!ytRes.ok) {
      return res.status(502).json({ error: `YouTube search returned HTTP ${ytRes.status}.` });
    }

    const html = await ytRes.text();
    const match = html.match(/var ytInitialData = (\{.+?\});<\/script>/);
    if (!match) {
      return res.status(502).json({ error: 'Unable to parse YouTube search results right now.' });
    }

    const data = JSON.parse(match[1]);
    const renderers = collectVideoRenderers(data);
    const seen = new Set();
    const candidates = [];
    for (const r of renderers) {
      if (seen.has(r.videoId)) continue;
      const mapped = mapVideoRenderer(r);
      if (!mapped) continue;
      if (!allowJukebox && !isSingleSongTrack(mapped)) continue;
      seen.add(mapped.videoId);
      candidates.push(mapped);
      if (candidates.length >= 26) break;
    }

    const tracks = (await filterEmbeddableTracks(candidates)).slice(0, 18);
    return res.json({ source: 'youtube-web', jukebox: allowJukebox, tracks });
  } catch (err) {
    return res.status(502).json({
      error: `YouTube search failed: ${err instanceof Error ? err.message : 'Network error'}`,
    });
  }
});

async function isEmbeddableVideo(videoId) {
  try {
    const res = await fetch(
      `https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=${encodeURIComponent(videoId)}&format=json`,
      { signal: AbortSignal.timeout(2500) }
    );
    return res.ok;
  } catch {
    return true;
  }
}

async function filterEmbeddableTracks(tracks) {
  const checks = await Promise.all(
    tracks.map(async (t) => ((await isEmbeddableVideo(t.videoId)) ? t : null))
  );
  return checks.filter(Boolean);
}

function parseDurationMinutes(dur) {
  if (!dur || dur === 'LIVE') return 999;
  const parts = String(dur).split(':').map(Number);
  if (parts.some(Number.isNaN)) return 999;
  if (parts.length === 3) return parts[0] * 60 + parts[1];
  if (parts.length === 2) return parts[0];
  return 0;
}

function isSingleSongTrack(track) {
  const lower = (track.title || '').toLowerCase();
  const banned = [
    'jukebox',
    'full album',
    'non stop',
    'non-stop',
    'mashup',
    'compilation',
    'back to back',
    'medley',
    'playlist',
    'all songs',
    'hits of',
    '1 hour',
    '2 hour',
    '3 hour',
  ];
  if (banned.some((b) => lower.includes(b))) return false;
  const mins = parseDurationMinutes(track.duration);
  return mins >= 1 && mins <= 10;
}

app.get('/api/youtube/tamil-fresh', async (_req, res) => {
  try {
    const queries = [
      'new tamil video song 2025 2026 official',
      'trending tamil melody video song',
    ];
    const candidates = [];
    const seen = new Set();
    for (const q of queries) {
      const ytUrl = `https://www.youtube.com/results?search_query=${encodeURIComponent(q)}`;
      const ytRes = await fetch(ytUrl, {
        headers: {
          'User-Agent':
            'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36',
          'Accept-Language': 'en-US,en;q=0.9',
        },
      });
      if (!ytRes.ok) continue;
      const html = await ytRes.text();
      const match = html.match(/var ytInitialData = (\{.+?\});<\/script>/);
      if (!match) continue;
      const data = JSON.parse(match[1]);
      for (const r of collectVideoRenderers(data)) {
        if (seen.has(r.videoId)) continue;
        const mapped = mapVideoRenderer(r);
        if (mapped && isSingleSongTrack(mapped)) {
          seen.add(mapped.videoId);
          candidates.push(mapped);
        }
        if (candidates.length >= 24) break;
      }
      if (candidates.length >= 24) break;
    }
    const all = (await filterEmbeddableTracks(candidates)).slice(0, 16);
    return res.json({ tracks: all });
  } catch (err) {
    return res.status(502).json({
      error: `Failed to fetch Tamil songs: ${err instanceof Error ? err.message : 'Network error'}`,
    });
  }
});

function extractSpotifyPlaylistId(input) {
  if (!input || typeof input !== 'string') return null;
  const trimmed = input.trim();
  if (/^[a-zA-Z0-9]{22}$/.test(trimmed)) return trimmed;
  const uriMatch = trimmed.match(/spotify:playlist:([a-zA-Z0-9]{15,30})/);
  if (uriMatch) return uriMatch[1];
  try {
    const u = new URL(trimmed);
    if (u.hostname.includes('spotify.com')) {
      const m = u.pathname.match(/\/playlist\/([a-zA-Z0-9]{15,30})/);
      if (m) return m[1];
    }
  } catch {
    return null;
  }
  return null;
}

async function findBestYouTubeSong(title, artist) {
  const cleanArtist = String(artist || '').replace(/\u00a0/g, ' ').split(',')[0].trim();
  const query = `${title} ${cleanArtist} official audio song`;
  const ytUrl = `https://www.youtube.com/results?search_query=${encodeURIComponent(query)}`;
  try {
    const ytRes = await fetch(ytUrl, {
      headers: {
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36',
        'Accept-Language': 'en-US,en;q=0.9',
      },
    });
    if (!ytRes.ok) return null;
    const html = await ytRes.text();
    const match = html.match(/var ytInitialData = (\{.+?\});<\/script>/);
    if (!match) return null;
    const data = JSON.parse(match[1]);
    const renderers = collectVideoRenderers(data);
    const pool = [];
    for (const r of renderers) {
      const mapped = mapVideoRenderer(r);
      if (mapped && isSingleSongTrack(mapped)) pool.push(mapped);
      if (pool.length >= 4) break;
    }
    const embeddable = await filterEmbeddableTracks(pool);
    return embeddable[0] || pool[0] || null;
  } catch {
    return null;
  }
}

app.get('/api/spotify/import', async (req, res) => {
  const rawUrl = String(req.query.url || '').trim();
  const playlistId = extractSpotifyPlaylistId(rawUrl);
  if (!playlistId) {
    return res.status(400).json({
      error: 'Please enter a valid public Spotify playlist URL (e.g. https://open.spotify.com/playlist/...).',
    });
  }

  try {
    const spRes = await fetch(`https://open.spotify.com/embed/playlist/${playlistId}`, {
      headers: {
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36',
      },
    });
    if (!spRes.ok) {
      return res.status(404).json({
        error: 'Unable to load Spotify playlist. Make sure the playlist is public.',
      });
    }
    const html = await spRes.text();
    const nextMatch = html.match(/<script id="__NEXT_DATA__" type="application\/json">(.+?)<\/script>/);
    if (!nextMatch) {
      return res.status(502).json({ error: 'Could not read tracks from this Spotify playlist.' });
    }
    const payload = JSON.parse(nextMatch[1]);
    const entity = payload?.props?.pageProps?.state?.data?.entity;
    const rawTracks = Array.isArray(entity?.trackList) ? entity.trackList : [];
    if (rawTracks.length === 0) {
      return res.status(404).json({ error: 'No tracks found in this Spotify playlist.' });
    }

    const playlistTitle = String(entity?.name || 'Imported Spotify Playlist').slice(0, 100);
    const slice = rawTracks.slice(0, 25);
    const matched = [];
    const seenIds = new Set();

    for (let i = 0; i < slice.length; i += 5) {
      const batch = slice.slice(i, i + 5);
      const results = await Promise.all(
        batch.map((item) => findBestYouTubeSong(item.title || '', item.subtitle || ''))
      );
      for (const track of results) {
        if (track && !seenIds.has(track.videoId)) {
          seenIds.add(track.videoId);
          matched.push(track);
        }
      }
    }

    if (matched.length === 0) {
      return res.status(404).json({ error: 'No playable YouTube matches found for this playlist.' });
    }

    return res.json({
      title: playlistTitle,
      totalInPlaylist: rawTracks.length,
      importedCount: matched.length,
      tracks: matched,
    });
  } catch (err) {
    return res.status(502).json({
      error: `Spotify import failed: ${err instanceof Error ? err.message : 'Network error'}`,
    });
  }
});

app.get('/api/youtube/lyrics', async (req, res) => {
  const rawTitle = String(req.query.title || '').trim();
  const rawArtist = String(req.query.artist || '').trim();
  if (!rawTitle) {
    return res.status(400).json({ error: 'Track title is required.' });
  }

  // Strip common YouTube channel/video suffixes for clean lyrics matching
  const cleanedTitle = rawTitle
    .replace(/[\(\[][^\)\]]*(official|video|lyric|audio|4k|8k|hd|teaser|promo|tamil|full\s*song|bgm|mv)[^\)\]]*[\)\]]/gi, ' ')
    .replace(/\s*\|\s*.+$/, ' ')
    .replace(/\s*[-–—]\s*(official|video|lyric|audio).*$/i, ' ')
    .replace(/^@\S+\s*[-–—]?\s*/i, '')
    .replace(/\s+/g, ' ')
    .trim();

  const songHead = cleanedTitle.split(/\s*[-–—]\s*/)[0].trim() || cleanedTitle;
  const searchTerm = [songHead, rawArtist.replace(/think music india|sony music south|sun tv|divo music|t-series tamil|saregamapa|aditya music/gi, '')]
    .filter(Boolean)
    .join(' ')
    .trim();

  try {
    const lrRes = await fetch(`https://lrclib.net/api/search?q=${encodeURIComponent(searchTerm)}`, {
      headers: { 'User-Agent': 'Auromax/1.4.0' },
    });
    if (!lrRes.ok) {
      return res.status(404).json({ error: 'Lyrics unavailable right now.' });
    }
    const items = await lrRes.json();
    if (!Array.isArray(items) || items.length === 0) {
      const retryRes = await fetch(`https://lrclib.net/api/search?q=${encodeURIComponent(songHead)}`, {
        headers: { 'User-Agent': 'Auromax/1.4.0' },
      });
      const retryItems = retryRes.ok ? await retryRes.json() : [];
      if (!Array.isArray(retryItems) || retryItems.length === 0) {
        return res.status(404).json({ error: 'No lyrics found for this track yet.' });
      }
      const best = retryItems.find((x) => x.syncedLyrics || x.plainLyrics) || retryItems[0];
      return res.json({
        trackName: best.trackName || songHead,
        artistName: best.artistName || rawArtist,
        syncedLyrics: best.syncedLyrics || '',
        plainLyrics: best.plainLyrics || '',
      });
    }
    const best = items.find((x) => x.syncedLyrics) || items.find((x) => x.plainLyrics) || items[0];
    return res.json({
      trackName: best.trackName || songHead,
      artistName: best.artistName || rawArtist,
      syncedLyrics: best.syncedLyrics || '',
      plainLyrics: best.plainLyrics || '',
    });
  } catch (err) {
    return res.status(502).json({
      error: `Lyrics lookup failed: ${err instanceof Error ? err.message : 'Network error'}`,
    });
  }
});

app.get(['/auromax.apk', '/surya-yt.apk'], (_req, res) => {
  const apkPath = path.join(__dirname, 'public', 'auromax.apk');
  res.setHeader('Content-Type', 'application/vnd.android.package-archive');
  res.setHeader('Content-Disposition', 'attachment; filename="Auromax.apk"');
  res.sendFile(apkPath);
});

const distDir = path.join(__dirname, 'dist');
app.use(express.static(distDir));

app.get('*', (_req, res) => {
  res.sendFile(path.join(distDir, 'index.html'));
});

app.listen(PORT, HOST, () => {
  console.log(`Auromax server listening at http://localhost:${PORT}`);
});
