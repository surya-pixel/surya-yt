import { useCallback, useEffect, useRef, useState } from 'react';
import type { RepeatMode, Track } from '../types';

declare global {
  interface Window {
    YT?: {
      Player: new (
        elementId: string,
        options: {
          height?: string | number;
          width?: string | number;
          videoId?: string;
          playerVars?: Record<string, string | number>;
          events?: {
            onReady?: (event: { target: YTPlayerInstance }) => void;
            onStateChange?: (event: { data: number; target: YTPlayerInstance }) => void;
            onError?: (event: { data: number }) => void;
          };
        }
      ) => YTPlayerInstance;
      PlayerState: {
        UNSTARTED: number;
        ENDED: number;
        PLAYING: number;
        PAUSED: number;
        BUFFERING: number;
        CUED: number;
      };
    };
    onYouTubeIframeAPIReady?: () => void;
  }
}

interface YTPlayerInstance {
  loadVideoById: (videoId: string) => void;
  cueVideoById: (videoId: string) => void;
  playVideo: () => void;
  pauseVideo: () => void;
  seekTo: (seconds: number, allowSeekAhead: boolean) => void;
  setVolume: (volume: number) => void;
  mute: () => void;
  unMute: () => void;
  setPlaybackRate: (rate: number) => void;
  getCurrentTime: () => number;
  getDuration: () => number;
  getPlayerState: () => number;
  destroy: () => void;
}

interface UseYouTubePlayerOptions {
  containerId: string;
  currentTrack: Track | null;
  repeatMode: RepeatMode;
  onTrackEnded: () => void;
  onTrackError: (message: string) => void;
}

export function useYouTubePlayer({
  containerId,
  currentTrack,
  repeatMode,
  onTrackEnded,
  onTrackError,
}: UseYouTubePlayerOptions) {
  const playerRef = useRef<YTPlayerInstance | null>(null);
  const [isReady, setIsReady] = useState(false);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isBuffering, setIsBuffering] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [volume, setVolumeState] = useState(85);
  const [isMuted, setIsMuted] = useState(false);
  const [playbackRate, setPlaybackRateState] = useState(1);

  const repeatRef = useRef(repeatMode);
  repeatRef.current = repeatMode;
  const onEndedRef = useRef(onTrackEnded);
  onEndedRef.current = onTrackEnded;
  const onErrorRef = useRef(onTrackError);
  onErrorRef.current = onTrackError;
  const pendingVideoRef = useRef<string | null>(null);
  const lastLoadedVideoRef = useRef<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    const initPlayer = () => {
      if (cancelled || !window.YT?.Player) return;
      const el = document.getElementById(containerId);
      if (!el || playerRef.current) return;

      playerRef.current = new window.YT.Player(containerId, {
        width: '100%',
        height: '100%',
        playerVars: {
          autoplay: 0,
          controls: 1,
          modestbranding: 1,
          rel: 0,
          playsinline: 1,
          origin: window.location.origin,
        },
        events: {
          onReady: (e) => {
            if (cancelled) return;
            setIsReady(true);
            e.target.setVolume(volume);
            if (pendingVideoRef.current) {
              lastLoadedVideoRef.current = pendingVideoRef.current;
              e.target.loadVideoById(pendingVideoRef.current);
              pendingVideoRef.current = null;
            }
          },
          onStateChange: (e) => {
            if (cancelled || !window.YT) return;
            const state = e.data;
            if (state === window.YT.PlayerState.PLAYING) {
              setIsPlaying(true);
              setIsBuffering(false);
              const d = e.target.getDuration();
              if (d > 0) setDuration(d);
            } else if (state === window.YT.PlayerState.PAUSED) {
              setIsPlaying(false);
              setIsBuffering(false);
            } else if (state === window.YT.PlayerState.BUFFERING) {
              setIsBuffering(true);
            } else if (state === window.YT.PlayerState.ENDED) {
              setIsPlaying(false);
              setIsBuffering(false);
              if (repeatRef.current === 'one') {
                e.target.seekTo(0, true);
                e.target.playVideo();
              } else {
                onEndedRef.current();
              }
            }
          },
          onError: (e) => {
            if (cancelled) return;
            setIsPlaying(false);
            setIsBuffering(false);
            const code = e.data;
            if (code === 101 || code === 150) {
              onErrorRef.current(
                'The uploader disabled embedded playback for this video. Skipping or open on YouTube.'
              );
            } else if (code === 100) {
              onErrorRef.current('This YouTube video was removed or marked private.');
            } else {
              onErrorRef.current(`YouTube player error (code ${code}).`);
            }
          },
        },
      });
    };

    if (window.YT?.Player) {
      initPlayer();
    } else {
      const existing = document.querySelector('script[src="https://www.youtube.com/iframe_api"]');
      if (!existing) {
        const tag = document.createElement('script');
        tag.src = 'https://www.youtube.com/iframe_api';
        document.head.appendChild(tag);
      }
      const prevReady = window.onYouTubeIframeAPIReady;
      window.onYouTubeIframeAPIReady = () => {
        prevReady?.();
        initPlayer();
      };
    }

    return () => {
      cancelled = true;
      if (playerRef.current) {
        try {
          playerRef.current.destroy();
        } catch {
          // ignore cleanup errors
        }
        playerRef.current = null;
      }
    };
  }, [containerId]);

  useEffect(() => {
    if (!currentTrack?.videoId) return;
    setCurrentTime(0);
    setDuration(0);

    if (isReady && playerRef.current) {
      if (lastLoadedVideoRef.current !== currentTrack.videoId) {
        lastLoadedVideoRef.current = currentTrack.videoId;
        setIsBuffering(true);
        playerRef.current.loadVideoById(currentTrack.videoId);
      }
    } else {
      pendingVideoRef.current = currentTrack.videoId;
    }
  }, [currentTrack?.videoId, isReady]);

  useEffect(() => {
    if (!isPlaying) return;
    const id = window.setInterval(() => {
      const p = playerRef.current;
      if (!p) return;
      try {
        const t = p.getCurrentTime();
        const d = p.getDuration();
        if (Number.isFinite(t)) setCurrentTime(t);
        if (Number.isFinite(d) && d > 0) setDuration(d);
      } catch {
        // ignore transient iframe state errors
      }
    }, 500);
    return () => window.clearInterval(id);
  }, [isPlaying]);

  const togglePlay = useCallback(() => {
    const p = playerRef.current;
    if (!p || !isReady || !currentTrack) return;
    if (isPlaying) {
      p.pauseVideo();
    } else {
      p.playVideo();
    }
  }, [isReady, isPlaying, currentTrack]);

  const seekTo = useCallback(
    (seconds: number) => {
      const p = playerRef.current;
      if (!p || !isReady) return;
      setCurrentTime(seconds);
      p.seekTo(seconds, true);
    },
    [isReady]
  );

  const setVolume = useCallback(
    (val: number) => {
      const clamped = Math.max(0, Math.min(100, val));
      setVolumeState(clamped);
      if (clamped > 0 && isMuted) {
        setIsMuted(false);
        playerRef.current?.unMute();
      }
      if (isReady) {
        playerRef.current?.setVolume(clamped);
      }
    },
    [isReady, isMuted]
  );

  const toggleMute = useCallback(() => {
    const p = playerRef.current;
    if (!p || !isReady) return;
    if (isMuted) {
      p.unMute();
      setIsMuted(false);
    } else {
      p.mute();
      setIsMuted(true);
    }
  }, [isReady, isMuted]);

  const setPlaybackRate = useCallback(
    (rate: number) => {
      setPlaybackRateState(rate);
      if (isReady) {
        playerRef.current?.setPlaybackRate(rate);
      }
    },
    [isReady]
  );

  const forcePlayVideo = useCallback((videoId: string) => {
    if (isReady && playerRef.current) {
      lastLoadedVideoRef.current = videoId;
      setIsBuffering(true);
      playerRef.current.loadVideoById(videoId);
    } else {
      pendingVideoRef.current = videoId;
    }
  }, [isReady]);

  return {
    isReady,
    isPlaying,
    isBuffering,
    currentTime,
    duration,
    volume,
    isMuted,
    playbackRate,
    togglePlay,
    seekTo,
    setVolume,
    toggleMute,
    setPlaybackRate,
    forcePlayVideo,
  };
}
