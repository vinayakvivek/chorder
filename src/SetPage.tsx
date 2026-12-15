import { useRef, useState, type PointerEvent } from 'react';
import { go, openOver } from './App';
import { countSongs, Notice } from './Home';
import { parseChord } from './model/chord';
import { moveSong, setKey, songsIn, toggleSong, type SetList } from './model/setlist';
import type { Song } from './model/song';
import { Icon, IconButton, MenuItem, Roots, Sheet } from './ui';

interface Props { set: SetList; songs: Song[]; onSave: (set: SetList) => void; onDelete: (set: SetList) => void }

export function SetPage({ set, songs, onSave, onDelete }: Props) {
  const [sheet, setSheet] = useState<'' | 'add' | 'menu' | 'rename' | 'delete'>('');
  const [picked, setPicked] = useState<string | null>(null);
  const shown = songsIn(set, songs);
  const close = () => { setSheet(''); setPicked(null); };
  const at = shown.findIndex((s) => s.id === picked);

  return (
    <main className="page">
      <header className="song-header overhang">
        <a className="icon" href={go.sets} aria-label="Back to set lists" title="Back to set lists"><Icon name="back" /></a>
        <h1>{set.name}</h1>
        <IconButton name="more" label="Set list options" onClick={() => setSheet('menu')} />
      </header>

      {shown.length === 0 ? (
        <Notice title="No songs yet" text="Add the songs you’ll play, then drag them into order."><button type="button" className="primary" onClick={() => setSheet('add')}><Icon name="add" />Add songs</button></Notice>
      ) : <>
        <SetSongs shown={shown} onPick={setPicked} onMove={(id, target) => onSave(moveSong(set, id, target))} />
        <footer className="dock">
          <div className="dock-inside">
            <button type="button" className="secondary" onClick={() => setSheet('add')}><Icon name="add" />Add songs</button>
            <button type="button" className="primary push" onClick={() => openOver(go.perform(set.id))}>Perform</button>
          </div>
        </footer>
      </>}

      {at >= 0 && (
        <Sheet title={shown[at].name} onClose={close}>
          {shown[at].key ? (
            <fieldset>
              <legend>Key for this set</legend>
              <Roots chosen={parseChord(shown[at].key)?.root} onPick={(root) => onSave(setKey(set, songs.find((s) => s.id === picked)!, root))} />
            </fieldset>
          ) : <p className="quiet">To play this in another key, edit the song and set its key first.</p>}
          <MenuItem onClick={() => { close(); openOver(go.perform(set.id, at)); }}>Perform from here</MenuItem>
          <MenuItem danger onClick={() => { close(); onSave(toggleSong(set, picked!)); }}>Remove from set list</MenuItem>
        </Sheet>
      )}
      {sheet === 'add' && <AddSongs set={set} songs={songs} onSave={onSave} onClose={close} />}
      {sheet === 'menu' && (
        <Sheet title={set.name} onClose={close}>
          <MenuItem onClick={() => setSheet('rename')}>Rename</MenuItem>
          <MenuItem onClick={() => { const copy = { ...set, id: crypto.randomUUID(), name: `${set.name} copy` }; onSave(copy); location.hash = go.set(copy.id); }}>Duplicate set list</MenuItem>
          <MenuItem danger onClick={() => setSheet('delete')}>Delete set list</MenuItem>
        </Sheet>
      )}
      {sheet === 'rename' && <NameSheet key="rename" title="Rename set list" action="Save name" start={set.name} onClose={close} onDone={(name) => { close(); onSave({ ...set, name }); }} />}
      {sheet === 'delete' && (
        <Sheet key="delete" title={`Delete “${set.name}”?`} onClose={close}>
          <p>The songs in it are kept.</p>
          <div className="answers">
            <button type="button" className="text" onClick={close}>Keep it</button>
            <button type="button" className="text danger" onClick={() => onDelete(set)}>Delete set list</button>
          </div>
        </Sheet>
      )}
    </main>
  );
}

/** The running order. Drag a row by its handle, or use the arrow keys on the handle. */
function SetSongs({ shown, onPick, onMove }: { shown: Song[]; onPick: (id: string) => void; onMove: (id: string, target: string) => void }) {
  const [drag, setDrag] = useState<{ from: number; by: number } | null>(null);
  const start = useRef({ y: 0, height: 1 });
  const to = drag && Math.min(shown.length - 1, Math.max(0, drag.from + Math.round(drag.by / start.current.height)));

  const offset = (i: number) => {
    if (!drag || to === null) return 0;
    if (i === drag.from) return drag.by;
    if (i > drag.from && i <= to) return -start.current.height;
    if (i < drag.from && i >= to) return start.current.height;
    return 0;
  };
  const grab = (e: PointerEvent<HTMLButtonElement>, from: number) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    start.current = { y: e.pageY, height: e.currentTarget.closest('li')!.offsetHeight };
    setDrag({ from, by: 0 });
  };
  const drop = () => {
    if (drag && to !== null && to !== drag.from) onMove(shown[drag.from].id, shown[to].id);
    setDrag(null);
  };

  return (
    <ol className={`rows set${drag ? ' dragging' : ''}`}>
      {shown.map((song, i) => (
        <li key={song.id} className={drag?.from === i ? 'held' : ''} style={{ transform: `translateY(${offset(i)}px)` }}>
          <button type="button" className="row" onClick={() => onPick(song.id)}><i>{i + 1}</i><span>{song.name}</span><b>{song.key}</b></button>
          <IconButton
            name="grip" label={`Move ${song.name}`} className="grip"
            onPointerDown={(e) => grab(e, i)} onPointerMove={(e) => { if (drag) setDrag({ ...drag, by: e.pageY - start.current.y }); }} onPointerUp={drop} onPointerCancel={() => setDrag(null)}
            onKeyDown={(e) => {
              const target = shown[e.key === 'ArrowUp' ? i - 1 : e.key === 'ArrowDown' ? i + 1 : -1];
              if (target) { e.preventDefault(); onMove(song.id, target.id); }
            }}
          />
        </li>
      ))}
    </ol>
  );
}

function AddSongs({ set, songs, onSave, onClose }: { set: SetList; songs: Song[]; onSave: (set: SetList) => void; onClose: () => void }) {
  const [query, setQuery] = useState('');
  const shown = songs.filter((s) => s.name.toLowerCase().includes(query.trim().toLowerCase())).sort((a, b) => a.name.localeCompare(b.name));
  return (
    <Sheet title="Add songs" onClose={onClose}>
      {songs.length === 0 && <p>You haven’t written any songs yet.</p>}
      {songs.length > 8 && <label className="field">Search<input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Song name" /></label>}
      <ul className="picks">
        {shown.map((song) => {
          const on = set.songs.some((s) => s.id === song.id);
          return <li key={song.id}><button type="button" role="checkbox" aria-checked={on} onClick={() => onSave(toggleSong(set, song.id))}><em>{on && <Icon name="check" />}</em><span>{song.name}</span><b>{song.key}</b></button></li>;
        })}
      </ul>
      <button type="button" className="primary wide" onClick={onClose}>Done, {countSongs(songsIn(set, songs).length).toLowerCase()}</button>
    </Sheet>
  );
}

export function NameSheet({ title, action, start = '', onClose, onDone }: { title: string; action: string; start?: string; onClose: () => void; onDone: (name: string) => void }) {
  const [name, setName] = useState(start);
  return (
    <Sheet title={title} onClose={onClose}>
      <form onSubmit={(e) => { e.preventDefault(); if (name.trim()) onDone(name.trim()); }}>
        <label className="field">Name<input autoFocus placeholder="Friday gig" autoCapitalize="sentences" value={name} onChange={(e) => setName(e.target.value)} /></label>
        <button type="submit" className="primary" disabled={!name.trim()}>{action}</button>
      </form>
    </Sheet>
  );
}
