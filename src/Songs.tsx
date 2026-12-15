import { useState, type ReactNode } from 'react';
import { go } from './App';
import { signOut, type User } from './firebase';
import { newSong, type Song } from './model/song';
import { APK_URL, Icon, IconButton, KeyPicker, MenuItem, Sheet, TempoField, toTempo } from './ui';

interface Props { user: User; songs: Song[] | null; failed: boolean; missing: boolean; onRetry: () => void; onSave: (song: Song) => void }

export function Songs({ user, songs, failed, missing, onRetry, onSave }: Props) {
  const [query, setQuery] = useState('');
  const [creating, setCreating] = useState(false);
  const [account, setAccount] = useState(false);

  const none = songs?.length === 0;
  const wanted = query.trim().toLowerCase();
  const shown = (songs ?? []).filter((s) => s.name.toLowerCase().includes(wanted)).sort((a, b) => b.updatedAt - a.updatedAt);
  const newButton = <button type="button" className="primary" onClick={() => setCreating(true)}><Icon name="add" />New song</button>;

  return (
    <main className="page">
      <header className="songs-header">
        <h1>Songs</h1>
        {!!songs?.length && !failed && newButton}
        <button type="button" className="account" aria-label="Account" onClick={() => setAccount(true)}><span>{(user.name || user.email).slice(0, 1).toUpperCase()}</span></button>
      </header>

      {missing && <p className="note">That song isn’t here any more.</p>}

      {failed ? <Notice title="Couldn’t load your songs" text="Check your connection, then try again."><button type="button" className="primary" onClick={onRetry}>Try again</button></Notice>
        : !songs ? <p className="note">Loading songs…</p>
        : none ? <Notice title="Write your first song" text="Give it a name and a key, then add the chords.">{newButton}</Notice>
        : <>
            <div className="search">
              <Icon name="search" />
              <input type="text" aria-label="Search songs" placeholder="Search songs" value={query} onChange={(e) => setQuery(e.target.value)} />
              {query && <IconButton name="close" label="Clear search" onClick={() => setQuery('')} />}
            </div>
            {shown.length === 0 && <p className="note">No songs match “{query.trim()}”.</p>}
            <ul className="song-list">
              {shown.map((song) => <li key={song.id}><a href={go.song(song.id)}><span>{song.name}</span><b>{song.key}</b></a></li>)}
            </ul>
          </>}

      {creating && <NewSong onClose={() => setCreating(false)} onCreate={(song) => { onSave(song); location.hash = go.edit(song.id); }} />}
      {account && (
        <Sheet title={user.name || 'Account'} onClose={() => setAccount(false)}>
          <p className="quiet">{user.email}</p>
          <a className="menu-item" href={APK_URL}>Download for Android<small>The same songs, on your phone</small></a>
          <MenuItem onClick={signOut}>Sign out</MenuItem>
        </Sheet>
      )}
    </main>
  );
}

const Notice = ({ title, text, children }: { title: string; text: string; children: ReactNode }) => (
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
