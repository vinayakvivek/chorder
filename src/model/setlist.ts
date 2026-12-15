import { keySteps, parseChord } from './chord';
import { transposed, type Song } from './song';

/** A song's place in a set. `key` is the note to play it in, or '' for however the song is saved. */
export interface SetSong { id: string; key: string }
export interface SetList { id: string; name: string; songs: SetSong[]; updatedAt: number }

export const newSet = (name: string): SetList => ({ id: crypto.randomUUID(), name: name.trim(), songs: [], updatedAt: 0 });

/** Stored in Firestore under users/{uid}/setlists. The Android app uses the same layout. */
export const setToData = ({ name, songs, updatedAt }: SetList) => ({ name, songs: songs.map(({ id, key }) => ({ id, key })), serverTimestamp: updatedAt });

export const setFromData = (id: string, data: any): SetList => ({
  id,
  name: typeof data.name === 'string' ? data.name : '',
  songs: (Array.isArray(data.songs) ? data.songs : []).filter((s: any) => s?.id).map((s: any) => ({ id: s.id, key: s.key ?? '' })),
  updatedAt: Number(data.serverTimestamp) || 0,
});

/** The songs in playing order, in the keys chosen for this set. Songs deleted since are left out. */
export const songsIn = (set: SetList, songs: Song[]): Song[] => set.songs.flatMap(({ id, key }) => {
  const song = songs.find((s) => s.id === id);
  return song ? [transposed(song, keySteps(song.key, key))] : [];
});

export const toggleSong = (set: SetList, id: string): SetList => ({
  ...set,
  songs: set.songs.some((s) => s.id === id) ? set.songs.filter((s) => s.id !== id) : [...set.songs, { id, key: '' }],
});

export const setKey = (set: SetList, song: Song, root: string): SetList => ({
  ...set,
  songs: set.songs.map((s) => (s.id === song.id ? { id: s.id, key: parseChord(song.key)?.root === root ? '' : root } : s)),
});

/** Puts one song where another one is now. */
export function moveSong(set: SetList, id: string, target: string): SetList {
  const moving = set.songs.find((s) => s.id === id);
  const to = set.songs.findIndex((s) => s.id === target);
  return moving && to >= 0 ? { ...set, songs: set.songs.filter((s) => s !== moving).toSpliced(to, 0, moving) } : set;
}
