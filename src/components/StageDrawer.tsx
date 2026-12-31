import { useState } from 'react';
import { Disc3, ExternalLink, ListMusic, Play, Trash2, Tv, X } from 'lucide-react';
import type { Track } from '../types';

interface StageDrawerProps {
  isOpen: boolean;
  currentTrack: Track | null;
  queue: Track[];
  queueIndex: number;
  isPlaying: boolean;
  playerError: string | null;
  onClose: () => void;
  onSelectQueueIndex: (index: number) => void;
  onRemoveFromQueue: (index: number) => void;
  onClearQueue: () => void;
}

export function StageDrawer({
  isOpen,
  currentTrack,
  queue,
  queueIndex,
  isPlaying,
  playerError,
  onClose,
  onSelectQueueIndex,
  onRemoveFromQueue,
  onClearQueue,
}: StageDrawerProps) {
  const [visualMode, setVisualMode] = useState<'video' | 'vinyl'>('video');

  return (
    <aside className={`stage-drawer ${isOpen ? 'open' : 'collapsed'}`} aria-label="Now Playing Stage">
      <div className="stage-header">
        <div className="stage-tabs">
          <button
            type="button"
            className={`stage-tab ${visualMode === 'video' ? 'active' : ''}`}
            onClick={() => setVisualMode('video')}
          >
            <Tv size={14} />
            <span>YouTube Video</span>
          </button>
          <button
            type="button"
            className={`stage-tab ${visualMode === 'vinyl' ? 'active' : ''}`}
            onClick={() => setVisualMode('vinyl')}
          >
            <Disc3 size={14} />
            <span>Vinyl Deck</span>
          </button>
        </div>
        <button
          type="button"
          className="icon-btn mobile-only-close"
          onClick={onClose}
          aria-label="Close stage drawer"
        >
          <X size={16} />
        </button>
      </div>

      <div className="stage-screen-wrap">
        <div className="yt-host-box">
          <div id="yt-player-host" />
        </div>

        {(!currentTrack || visualMode === 'vinyl') && (
          <div className="vinyl-overlay">
            {currentTrack ? (
              <>
                <div className={`vinyl-disc ${isPlaying ? 'spinning' : ''}`}>
                  <img src={currentTrack.thumbnail} alt={currentTrack.title} />
                  <span className="vinyl-spindle" />
                </div>
                <div className="spectrum-bars" aria-hidden="true">
                  {Array.from({ length: 14 }).map((_, i) => (
                    <span
                      key={i}
                      className={`spec-bar ${isPlaying ? 'active' : ''}`}
                      style={{ animationDelay: `${(i % 7) * 0.11}s` }}
                    />
                  ))}
                </div>
              </>
            ) : (
              <div className="vinyl-empty">
                <Disc3 size={34} />
                <p>No track loaded</p>
              </div>
            )}
          </div>
        )}
      </div>

      {playerError && (
        <div className="stage-error-banner" role="alert">
          <span>{playerError}</span>
          {currentTrack && (
            <a
              href={`https://www.youtube.com/watch?v=${currentTrack.videoId}`}
              target="_blank"
              rel="noopener noreferrer"
              className="yt-external-link"
            >
              Watch on YouTube <ExternalLink size={12} />
            </a>
          )}
        </div>
      )}

      {currentTrack && (
        <div className="stage-now-card">
          <div className="stage-now-title">{currentTrack.title}</div>
          <div className="stage-now-sub">
            <span>{currentTrack.artist}</span>
            <a
              href={`https://www.youtube.com/watch?v=${currentTrack.videoId}`}
              target="_blank"
              rel="noopener noreferrer"
              className="yt-external-link"
            >
              YouTube <ExternalLink size={12} />
            </a>
          </div>
        </div>
      )}

      <div className="queue-section">
        <div className="queue-header">
          <div className="queue-title">
            <ListMusic size={15} />
            <span>Up Next ({queue.length})</span>
          </div>
          {queue.length > 0 && (
            <button type="button" className="text-btn" onClick={onClearQueue}>
              Clear
            </button>
          )}
        </div>

        <div className="queue-list">
          {queue.length === 0 ? (
            <p className="queue-empty">Queue is empty. Play a station or add tracks from Search.</p>
          ) : (
            queue.map((track, idx) => {
              const isActive = idx === queueIndex;
              return (
                <div
                  key={`${track.videoId}-${idx}`}
                  className={`queue-item ${isActive ? 'active' : ''}`}
                >
                  <button
                    type="button"
                    className="queue-item-main"
                    onClick={() => onSelectQueueIndex(idx)}
                  >
                    <img src={track.thumbnail} alt="" className="queue-thumb" />
                    <div className="queue-item-text">
                      <span className="queue-item-title">{track.title}</span>
                      <span className="queue-item-artist">{track.artist}</span>
                    </div>
                  </button>
                  <div className="queue-item-actions">
                    {isActive ? (
                      <span className="playing-badge">NOW</span>
                    ) : (
                      <button
                        type="button"
                        className="icon-btn"
                        onClick={() => onSelectQueueIndex(idx)}
                        title="Play now"
                        aria-label={`Play ${track.title}`}
                      >
                        <Play size={13} />
                      </button>
                    )}
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={() => onRemoveFromQueue(idx)}
                      title="Remove from queue"
                      aria-label={`Remove ${track.title}`}
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </aside>
  );
}
