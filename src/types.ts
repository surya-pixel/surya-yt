export interface Track {
  videoId: string;
  title: string;
  artist: string;
  thumbnail: string;
  duration: string;
  viewCount?: string;
  addedAt?: string;
}

export interface Station {
  id: string;
  name: string;
  tagline: string;
  mood: string;
  accent: string;
  tracks: Track[];
}

export interface Playlist {
  id: string;
  ownerId: string;
  title: string;
  description: string;
  coverUrl: string;
  tracks: Track[];
  createdAt: string;
  updatedAt: string;
}

export interface LikedTrack extends Track {
  id: string;
  ownerId: string;
  likedAt: string;
}

export interface ListeningHistoryItem extends Track {
  id: string;
  ownerId: string;
  playCount: number;
  lastPlayedAt: string;
}

export type ViewMode = 'discover' | 'search' | 'library' | 'history';
export type RepeatMode = 'off' | 'all' | 'one';
