import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';
import { Editor } from './Editor';
import { deleteSong, onUser, saveSong, watchSongs, type SongList, type User } from './firebase';
import type { Song } from './model/song';
import { Reading } from './Reading';
import { SignIn } from './SignIn';
import { Songs } from './Songs';

export const go = {
  songs: '#/',
  song: (id: string) => `#/song/${id}`,
  edit: (id: string) => `#/song/${id}/edit`,
};

const onHash = (changed: () => void) => { addEventListener('hashchange', changed); return () => removeEventListener('hashchange', changed); };

export function App() {
  const [user, setUser] = useState<User | null>();
  useEffect(() => onUser(setUser), []);
  if (user === undefined) return null;
  return user ? <Library key={user.uid} user={user} /> : <SignIn />;
}

function Library({ user }: { user: User }) {
  const [list, setList] = useState<SongList | null>(null);
  const [failed, setFailed] = useState(false);
  const [message, setMessage] = useState('');
  const [, , id, editing] = useSyncExternalStore(onHash, () => location.hash).split('/');

  const watch = useCallback(() => { setFailed(false); return watchSongs(user.uid, setList, () => setFailed(true)); }, [user.uid]);
  useEffect(watch, [watch]);

  useEffect(() => { scrollTo(0, 0); }, [id, editing]);

  useEffect(() => {
    if (!message) return;
    const timer = setTimeout(() => setMessage(''), 6000);
    return () => clearTimeout(timer);
  }, [message]);

  const save = (song: Song) => {
    const stamped = { ...song, updatedAt: Date.now() };
    setList((now) => now && { ...now, waiting: true, songs: [stamped, ...now.songs.filter((s) => s.id !== song.id)] });
    saveSong(user.uid, stamped).catch((error) => { console.error(error); setMessage(`Couldn’t save “${song.name}”. Your account may not allow changes.`); });
  };

  const remove = (song: Song) => {
    location.hash = go.songs;
    deleteSong(user.uid, song.id).catch((error) => { console.error(error); setMessage(`Couldn’t delete “${song.name}”.`); });
  };

  // An empty copy on this device proves nothing until the server has answered.
  const songs = list && !(list.songs.length === 0 && list.fromDevice) ? list.songs : null;
  const song = songs?.find((s) => s.id === id);
  useEffect(() => { document.title = song ? `${song.name} – Chorder` : 'Chorder'; }, [song?.name]);

  return (
    <>
      {id && song && editing ? <Editor key={id} song={song} waiting={list!.waiting} onSave={save} />
        : id && song ? <Reading key={id} song={song} names={songs!.map((s) => s.name)} onSave={save} onDelete={remove} />
        : <Songs user={user} songs={songs} failed={failed} missing={!!id && !!songs} onRetry={watch} onSave={save} />}
      <div role="status" className={message ? 'toast' : ''}>{message}</div>
    </>
  );
}
