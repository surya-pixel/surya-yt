import {
  Heart,
  ListMusic,
  Pause,
  Play,
  Plus,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  Tv,
  Volume2,
  VolumeX,
} from 'lucide-react';
import type { RepeatMode, Track } from '../types';

interface PlayerBarProps {
  currentTrack: Track | null;
  isPlaying: boolean;
  isBuffering: boolean;
  currentTime: number;
  duration: number;
  volume: number;
  isMuted: boolean;
  shuffle: boolean;
  repeatMode: RepeatMode;
  playbackRate: number;
  isLiked: boolean;
  stageOpen: boolean;
  queueCount: number;
  onTogglePlay: () => void;
  onPrev: () => void;
  onNext: () => void;
  onSeek: (seconds: number) => void;
  onVolumeChange: (val: number) => void;
  onToggleMute: () => void;
  onToggleShuffle: () => void;
  onCycleRepeat: () => void;
  onChangeSpeed: (rate: number) => void;
  onToggleLike: () => void;
  onAddToPlaylist: () => void;
  onToggleStage: () => void;
}

export function formatTime(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) return '0:00';
  const total = Math.floor(seconds);
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  if (h > 0) {
    return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  }
  return `${m}:${String(s).padStart(2, '0')}`;
}

export function PlayerBar({
  currentTrack,
  isPlaying,
  isBuffering,
  currentTime,
  duration,
  volume,
  isMuted,
  shuffle,
  repeatMode,
  playbackRate,
  isLiked,
  stageOpen,
  queueCount,
  onTogglePlay,
  onPrev,
  onNext,
  onSeek,
  onVolumeChange,
  onToggleMute,
  onToggleShuffle,
  onCycleRepeat,
  onChangeSpeed,
  onToggleLike,
  onAddToPlaylist,
  onToggleStage,
}: PlayerBarProps) {
  const progressMax = duration > 0 ? duration : 100;
  const progressVal = duration > 0 ? Math.min(currentTime, duration) : 0;

  return (
    <footer className="player-bar" aria-label="Music playback controls">
      <div className="player-track-info">
        {currentTrack ? (
          <>
            <div className="player-thumb-wrap">
              <img src={currentTrack.thumbnail} alt={currentTrack.title} className="player-thumb" />
              {isPlaying && (
                <span className="eq-mini" aria-hidden="true">
                  <i />
                  <i />
                  <i />
                </span>
              )}
            </div>
            <div className="player-meta">
              <div className="player-title" title={currentTrack.title}>
                {currentTrack.title}
              </div>
              <div className="player-artist" title={currentTrack.artist}>
                {currentTrack.artist}
              </div>
            </div>
            <div className="player-quick-actions">
              <button
                type="button"
                className={`icon-btn ${isLiked ? 'liked' : ''}`}
                onClick={onToggleLike}
                title={isLiked ? 'Remove from Liked Songs' : 'Save to Liked Songs'}
                aria-label={isLiked ? 'Remove from Liked Songs' : 'Save to Liked Songs'}
              >
                <Heart size={16} fill={isLiked ? 'currentColor' : 'none'} />
              </button>
              <button
                type="button"
                className="icon-btn"
                onClick={onAddToPlaylist}
                title="Add to playlist"
                aria-label="Add to playlist"
              >
                <Plus size={16} />
              </button>
            </div>
          </>
        ) : (
          <div className="player-empty-meta">
            <span className="dot-idle" />
            <span>Select any track or paste a YouTube link to play</span>
          </div>
        )}
      </div>

      <div className="player-center">
        <div className="player-transport">
          <button
            type="button"
            className={`icon-btn ${shuffle ? 'active' : ''}`}
            onClick={onToggleShuffle}
            title="Shuffle"
            aria-label="Toggle shuffle"
          >
            <Shuffle size={16} />
          </button>
          <button
            type="button"
            className="icon-btn"
            onClick={onPrev}
            disabled={!currentTrack}
            title="Previous track"
            aria-label="Previous track"
          >
            <SkipBack size={18} />
          </button>
          <button
            type="button"
            className="play-main-btn"
            onClick={onTogglePlay}
            disabled={!currentTrack}
            title={isPlaying ? 'Pause' : 'Play'}
            aria-label={isPlaying ? 'Pause' : 'Play'}
          >
            {isBuffering ? (
              <span className="spinner-mini" />
            ) : isPlaying ? (
              <Pause size={18} fill="currentColor" />
            ) : (
              <Play size={18} fill="currentColor" style={{ marginLeft: 2 }} />
            )}
          </button>
          <button
            type="button"
            className="icon-btn"
            onClick={onNext}
            disabled={!currentTrack}
            title="Next track"
            aria-label="Next track"
          >
            <SkipForward size={18} />
          </button>
          <button
            type="button"
            className={`icon-btn ${repeatMode !== 'off' ? 'active' : ''}`}
            onClick={onCycleRepeat}
            title={`Repeat: ${repeatMode}`}
            aria-label={`Repeat mode ${repeatMode}`}
          >
            {repeatMode === 'one' ? <Repeat1 size={16} /> : <Repeat size={16} />}
          </button>
        </div>

        <div className="player-scrubber">
          <span className="timecode">{formatTime(currentTime)}</span>
          <input
            type="range"
            className="seek-slider"
            min={0}
            max={progressMax}
            value={progressVal}
            disabled={!currentTrack || duration <= 0}
            onChange={(e) => onSeek(Number(e.target.value))}
            aria-label="Seek track position"
          />
          <span className="timecode">
            {duration > 0 ? formatTime(duration) : currentTrack?.duration || '0:00'}
          </span>
        </div>
      </div>

      <div className="player-extras">
        <select
          className="speed-select"
          value={playbackRate}
          onChange={(e) => onChangeSpeed(Number(e.target.value))}
          aria-label="Playback speed"
          title="Playback speed"
        >
          <option value={0.75}>0.75x</option>
          <option value={1}>1.0x</option>
          <option value={1.25}>1.25x</option>
          <option value={1.5}>1.5x</option>
        </select>

        <div className="volume-group">
          <button
            type="button"
            className="icon-btn"
            onClick={onToggleMute}
            aria-label={isMuted ? 'Unmute' : 'Mute'}
            title={isMuted ? 'Unmute' : 'Mute'}
          >
            {isMuted || volume === 0 ? <VolumeX size={16} /> : <Volume2 size={16} />}
          </button>
          <input
            type="range"
            className="volume-slider"
            min={0}
            max={100}
            value={isMuted ? 0 : volume}
            onChange={(e) => onVolumeChange(Number(e.target.value))}
            aria-label="Volume"
          />
        </div>

        <button
          type="button"
          className={`stage-toggle-btn ${stageOpen ? 'active' : ''}`}
          onClick={onToggleStage}
          aria-label="Toggle video stage and queue"
        >
          <Tv size={15} />
          <span>Stage</span>
          {queueCount > 0 && <span className="queue-pill">{queueCount}</span>}
        </button>
      </div>
    </footer>
  );
}
