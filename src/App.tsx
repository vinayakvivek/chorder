import { useCallback, useEffect, useState, useSyncExternalStore, type Dispatch, type SetStateAction } from 'react';
import { Editor } from './Editor';
import { onUser, setStore, songStore, type User, type Watched } from './firebase';
import { Home } from './Home';
import { songsIn, type SetList } from './model/setlist';
import type { Song } from './model/song';
import { Reading } from './Reading';
import { SetPage } from './SetPage';
import { SignIn } from './SignIn';
import { Stage } from './Stage';

export const go = {
  songs: '#/',
  sets: '#/sets',
  song: (id: string) => `#/song/${id}`,
  edit: (id: string) => `#/song/${id}/edit`,
  pages: (id: string) => `#/song/${id}/pages`,
  set: (id: string) => `#/set/${id}`,
  perform: (id: string, from = 0) => `#/set/${id}/perform/${from}`,
};

/** Opens something on top of this page, so that closing it and the browser's Back button do the same thing. */
export const openOver = (hash: string) => { location.hash = hash; history.replaceState({ over: true }, ''); };
export const closeTo = (hash: string) => { if (history.state?.over) history.back(); else location.replace(hash); };

const onHash = (changed: () => void) => { addEventListener('hashchange', changed); return () => removeEventListener('hashchange', changed); };

export function App() {
  const [user, setUser] = useState<User | null>();
  useEffect(() => onUser(setUser), []);
  if (user === undefined) return null;
  return user ? <Library key={user.uid} user={user} /> : <SignIn />;
}

/** An empty copy on this device proves nothing until the server has answered. */
const known = <T,>(now: Watched<T> | null) => (now && !(now.items.length === 0 && now.fromDevice) ? now.items : null);

const put = <T extends { id: string }>(tell: Dispatch<SetStateAction<Watched<T> | null>>, item: T) =>
  tell((now) => now && { ...now, waiting: true, items: [item, ...now.items.filter((x) => x.id !== item.id)] });

function Library({ user }: { user: User }) {
  const [songList, setSongList] = useState<Watched<Song> | null>(null);
  const [setLists, setSetLists] = useState<Watched<SetList> | null>(null);
  const [failed, setFailed] = useState(false);
  const [message, setMessage] = useState('');
  const [, kind, id, mode, from] = useSyncExternalStore(onHash, () => location.hash).split('/');

  const watch = useCallback(() => {
    setFailed(false);
    const stop = [songStore.watch(user.uid, setSongList, () => setFailed(true)), setStore.watch(user.uid, setSetLists, () => setFailed(true))];
    return () => stop.forEach((s) => s());
  }, [user.uid]);
  useEffect(watch, [watch]);

  useEffect(() => { scrollTo(0, 0); }, [kind, id, mode]);

  useEffect(() => {
    if (!message) return;
    const timer = setTimeout(() => setMessage(''), 6000);
    return () => clearTimeout(timer);
  }, [message]);

  const refused = (what: string) => (error: unknown) => { console.error(error); setMessage(what); };

  const saveSong = (song: Song) => {
    const stamped = { ...song, updatedAt: Date.now() };
    put(setSongList, stamped);
    songStore.save(user.uid, stamped).catch(refused(`Couldn’t save “${song.name}”. Your account may not allow changes.`));
  };
  const deleteSong = (song: Song) => {
    location.hash = go.songs;
    songStore.remove(user.uid, song.id).catch(refused(`Couldn’t delete “${song.name}”.`));
  };
  const saveSet = (set: SetList) => {
    const stamped = { ...set, updatedAt: Date.now() };
    put(setSetLists, stamped);
    setStore.save(user.uid, stamped).catch(refused(`Couldn’t save “${set.name}”. Your account may not allow changes.`));
  };
  const deleteSet = (set: SetList) => {
    location.hash = go.sets;
    setStore.remove(user.uid, set.id).catch(refused(`Couldn’t delete “${set.name}”.`));
  };

  const songs = known(songList);
  const sets = known(setLists);
  const song = kind === 'song' ? songs?.find((s) => s.id === id) : undefined;
  const set = kind === 'set' && songs ? sets?.find((s) => s.id === id) : undefined;
  const name = song?.name ?? set?.name;
  useEffect(() => { document.title = name ? `${name} – Chorder` : 'Chorder'; }, [name]);

  const inSets = kind === 'set' || kind === 'sets';
  const missing = !!id && !!songs && (!inSets || !!sets);
  return (
    <>
      {song && mode === 'edit' ? <Editor key={id} song={song} waiting={songList!.waiting} onSave={saveSong} />
        : song ? <Reading key={id} song={song} names={songs!.map((s) => s.name)} asPage={mode === 'pages'} onSave={saveSong} onDelete={deleteSong} />
        : set && mode === 'perform' ? <Stage key={id} songs={songsIn(set, songs!)} start={Number(from) || 0} fullScreen onSong={(n) => history.replaceState(history.state, '', go.perform(id, n))} onClose={() => closeTo(go.set(id))} />
        : set ? <SetPage key={id} set={set} songs={songs!} onSave={saveSet} onDelete={deleteSet} />
        : <Home user={user} tab={inSets ? 'sets' : 'songs'} songs={songs} sets={sets} failed={failed} missing={missing} onRetry={watch} onSaveSong={saveSong} onSaveSet={saveSet} />}
      <div role="status" className={message ? 'toast' : ''}>{message}</div>
    </>
  );
}
