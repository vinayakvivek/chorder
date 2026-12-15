import { useState, type ReactNode } from 'react';
import { go } from './App';
import { signOut, type User } from './firebase';
import { newSet, songsIn, type SetList } from './model/setlist';
import { newSong, type Song } from './model/song';
import { NameSheet } from './SetPage';
import { APK_URL, canAddToHomeScreen, Icon, IconButton, KeyPicker, MenuItem, onAppleTouch, Sheet, TempoField, toTempo } from './ui';

interface Props {
  user: User;
  tab: 'songs' | 'sets';
  songs: Song[] | null;
  sets: SetList[] | null;
  failed: boolean;
  missing: boolean;
  onRetry: () => void;
  onSaveSong: (song: Song) => void;
  onSaveSet: (set: SetList) => void;
}

const latest = (a: { updatedAt: number }, b: { updatedAt: number }) => b.updatedAt - a.updatedAt;
export const countSongs = (n: number) => (n === 0 ? 'No songs' : n === 1 ? '1 song' : `${n} songs`);

export function Home({ user, tab, songs, sets, failed, missing, onRetry, onSaveSong, onSaveSet }: Props) {
  const [creating, setCreating] = useState(false);
  const [account, setAccount] = useState(false);
  const inSets = tab === 'sets';
  const shown = inSets ? sets : songs;
  const newButton = (place = '') => <button type="button" className={`primary ${place}`} onClick={() => setCreating(true)}><Icon name="add" />{inSets ? 'New set list' : 'New song'}</button>;

  return (
    <main className="page home">
      <header className="home-header">
        <nav>
          <a href={go.songs} aria-current={inSets ? undefined : 'page'}>Songs</a>
          <a href={go.sets} aria-current={inSets ? 'page' : undefined}>Set lists</a>
        </nav>
        {!!shown?.length && !failed && newButton('floating')}
        <button type="button" className="account" aria-label="Account" onClick={() => setAccount(true)}><span>{(user.name || user.email).slice(0, 1).toUpperCase()}</span></button>
      </header>

      {missing && <p className="note">That {inSets ? 'set list' : 'song'} isn’t here any more.</p>}

      {failed ? <Notice title="Couldn’t load your songs" text="Check your connection, then try again."><button type="button" className="primary" onClick={onRetry}>Try again</button></Notice>
        : !shown || !songs ? <p className="note">Loading…</p>
        : shown.length > 0 ? (inSets ? <Sets sets={sets!} songs={songs} /> : <Songs songs={songs} />)
        : inSets ? <Notice title="Plan your first set" text="Pick songs, put them in order, then play through them on stage.">{newButton()}</Notice>
        : <Notice title="Write your first song" text="Give it a name and a key, then add the chords.">{newButton()}</Notice>}

      {creating && !inSets && <NewSong onClose={() => setCreating(false)} onCreate={(song) => { onSaveSong(song); location.hash = go.edit(song.id); }} />}
      {creating && inSets && <NameSheet title="New set list" action="Create set list" onClose={() => setCreating(false)} onDone={(name) => { const set = newSet(name); onSaveSet(set); location.hash = go.set(set.id); }} />}
      {account && (
        <Sheet title={user.name || 'Account'} onClose={() => setAccount(false)}>
          <p className="quiet">{user.email}</p>
          {!onAppleTouch && <a className="menu-item" href={APK_URL}>Download for Android<small>The same songs, on your phone</small></a>}
          {canAddToHomeScreen && <p className="menu-item">Install on this device<small>In Safari, tap Share, then Add to Home Screen</small></p>}
          <MenuItem onClick={signOut}>Sign out</MenuItem>
        </Sheet>
      )}
    </main>
  );
}

function Songs({ songs }: { songs: Song[] }) {
  const [query, setQuery] = useState('');
  const wanted = query.trim().toLowerCase();
  const shown = songs.filter((s) => s.name.toLowerCase().includes(wanted)).sort(latest);
  return (
    <>
      <div className="search">
        <Icon name="search" />
        <input type="text" aria-label="Search songs" placeholder="Search songs" value={query} onChange={(e) => setQuery(e.target.value)} />
        {query && <IconButton name="close" label="Clear search" onClick={() => setQuery('')} />}
      </div>
      {shown.length === 0 && <p className="note">No songs match “{query.trim()}”.</p>}
      <ul className="rows">
        {shown.map((song) => <li key={song.id}><a href={go.song(song.id)}><span>{song.name}</span><b>{song.key}</b></a></li>)}
      </ul>
    </>
  );
}

const Sets = ({ sets, songs }: { sets: SetList[]; songs: Song[] }) => (
  <ul className="rows">
    {[...sets].sort(latest).map((set) => <li key={set.id}><a href={go.set(set.id)}><span>{set.name}</span><small>{countSongs(songsIn(set, songs).length)}</small></a></li>)}
  </ul>
);

export const Notice = ({ title, text, children }: { title: string; text: string; children: ReactNode }) => (
  <section className="notice"><h2>{title}</h2><p>{text}</p>{children}</section>
);

function NewSong({ onClose, onCreate }: { onClose: () => void; onCreate: (song: Song) => void }) {
  const [name, setName] = useState('');
  const [key, setKey] = useState('');
  const [tempo, setTempo] = useState('');
  return (
    <Sheet title="New song" onClose={onClose}>
      <form onSubmit={(e) => { e.preventDefault(); if (name.trim()) onCreate(newSong(name, key, toTempo(tempo))); }}>
        <label className="field">Name<input autoFocus placeholder="Song name" autoCapitalize="words" value={name} onChange={(e) => setName(e.target.value)} /></label>
        <KeyPicker value={key} onChange={setKey} />
        <TempoField value={tempo} onChange={setTempo} />
        <button type="submit" className="primary" disabled={!name.trim()}>Create song</button>
      </form>
    </Sheet>
  );
}
