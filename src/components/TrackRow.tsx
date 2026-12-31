import { Heart, ListPlus, Pause, Play, Plus, Trash2 } from 'lucide-react';
import type { Track } from '../types';

interface TrackRowProps {
  track: Track;
  index?: number;
  isCurrent: boolean;
  isPlaying: boolean;
  isLiked: boolean;
  onPlay: (track: Track) => void;
  onQueue: (track: Track) => void;
  onToggleLike: (track: Track) => void;
  onAddToPlaylist: (track: Track) => void;
  onRemove?: () => void;
}

export function TrackRow({
  track,
  index,
  isCurrent,
  isPlaying,
  isLiked,
  onPlay,
  onQueue,
  onToggleLike,
  onAddToPlaylist,
  onRemove,
}: TrackRowProps) {
  return (
    <div className={`track-row ${isCurrent ? 'active' : ''}`}>
      <button
        type="button"
        className="track-row-play-trigger"
        onClick={() => onPlay(track)}
        aria-label={`Play ${track.title}`}
      >
        <div className="track-index-col">
          {isCurrent && isPlaying ? (
            <span className="eq-mini" aria-hidden="true">
              <i />
              <i />
              <i />
            </span>
          ) : (
            <span className="track-num">{index !== undefined ? index + 1 : '•'}</span>
          )}
          <span className="track-hover-play">
            {isCurrent && isPlaying ? <Pause size={14} /> : <Play size={14} fill="currentColor" />}
          </span>
        </div>

        <img src={track.thumbnail} alt={track.title} className="track-row-thumb" loading="lazy" />

        <div className="track-row-meta">
          <div className="track-row-title">{track.title}</div>
          <div className="track-row-artist">{track.artist}</div>
        </div>
      </button>

      <div className="track-row-right">
        <span className={`track-duration ${track.duration === 'LIVE' ? 'live' : ''}`}>
          {track.duration || 'YT'}
        </span>

        <button
          type="button"
          className={`icon-btn ${isLiked ? 'liked' : ''}`}
          onClick={() => onToggleLike(track)}
          title={isLiked ? 'Unlike' : 'Like track'}
          aria-label={isLiked ? `Unlike ${track.title}` : `Like ${track.title}`}
        >
          <Heart size={15} fill={isLiked ? 'currentColor' : 'none'} />
        </button>

        <button
          type="button"
          className="icon-btn"
          onClick={() => onQueue(track)}
          title="Add to queue"
          aria-label={`Add ${track.title} to queue`}
        >
          <ListPlus size={15} />
        </button>

        <button
          type="button"
          className="icon-btn"
          onClick={() => onAddToPlaylist(track)}
          title="Save to playlist"
          aria-label={`Save ${track.title} to playlist`}
        >
          <Plus size={15} />
        </button>

        {onRemove && (
          <button
            type="button"
            className="icon-btn danger"
            onClick={onRemove}
            title="Remove from playlist"
            aria-label={`Remove ${track.title} from playlist`}
          >
            <Trash2 size={15} />
          </button>
        )}
      </div>
    </div>
  );
}
