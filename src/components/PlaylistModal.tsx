import { useState } from 'react';
import { Check, FolderPlus, X } from 'lucide-react';
import type { Playlist, Track } from '../types';

interface PlaylistModalProps {
  track: Track | null;
  playlists: Playlist[];
  isOpen: boolean;
  onClose: () => void;
  onCreatePlaylist: (title: string, description: string, initialTrack?: Track) => Promise<void>;
  onAddTrackToPlaylist: (playlistId: string, track: Track) => Promise<void>;
}

export function PlaylistModal({
  track,
  playlists,
  isOpen,
  onClose,
  onCreatePlaylist,
  onAddTrackToPlaylist,
}: PlaylistModalProps) {
  const [newTitle, setNewTitle] = useState('');
  const [newDescription, setNewDescription] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newTitle.trim();
    if (!trimmed) {
      setError('Please enter a playlist name.');
      return;
    }
    setError(null);
    setSaving(true);
    try {
      await onCreatePlaylist(trimmed, newDescription.trim(), track || undefined);
      setNewTitle('');
      setNewDescription('');
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create playlist.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Playlist manager">
      <div className="modal-card">
        <div className="modal-header">
          <div>
            <h3>{track ? 'Save to Playlist' : 'Create New Playlist'}</h3>
            {track && <p className="modal-subtitle">{track.title}</p>}
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close modal">
            <X size={18} />
          </button>
        </div>

        {track && playlists.length > 0 && (
          <div className="modal-playlist-list">
            <div className="modal-section-label">Your Playlists</div>
            {playlists.map((pl) => {
              const alreadyIn = pl.tracks.some((t) => t.videoId === track.videoId);
              return (
                <button
                  key={pl.id}
                  type="button"
                  className="modal-playlist-item"
                  disabled={saving || alreadyIn}
                  onClick={async () => {
                    setSaving(true);
                    setError(null);
                    try {
                      await onAddTrackToPlaylist(pl.id, track);
                      onClose();
                    } catch (err) {
                      setError(err instanceof Error ? err.message : 'Failed to add track.');
                    } finally {
                      setSaving(false);
                    }
                  }}
                >
                  <div className="modal-pl-info">
                    <span className="modal-pl-title">{pl.title}</span>
                    <span className="modal-pl-count">{pl.tracks.length} tracks</span>
                  </div>
                  {alreadyIn ? (
                    <span className="added-tag">
                      <Check size={14} /> Added
                    </span>
                  ) : (
                    <span className="add-tag">Add</span>
                  )}
                </button>
              );
            })}
          </div>
        )}

        <form onSubmit={handleCreate} className="modal-form">
          <div className="modal-section-label">
            <FolderPlus size={14} />
            <span>{track ? 'Or start a new playlist' : 'Playlist details'}</span>
          </div>
          <input
            type="text"
            className="text-input"
            placeholder="Playlist name (e.g., Midnight Coding)"
            maxLength={100}
            value={newTitle}
            onChange={(e) => setNewTitle(e.target.value)}
            required
          />
          <input
            type="text"
            className="text-input"
            placeholder="Optional description"
            maxLength={300}
            value={newDescription}
            onChange={(e) => setNewDescription(e.target.value)}
          />
          {error && <p className="form-error">{error}</p>}
          <div className="modal-actions">
            <button type="button" className="btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn-primary" disabled={saving}>
              {saving ? 'Saving...' : track ? 'Create & Add Track' : 'Create Playlist'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
