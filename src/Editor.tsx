import { useEffect, useRef, useState } from 'react';
import { closeTo, go } from './App';
import { BarRows } from './Chart';
import { chordsInKey, ROOTS } from './model/chord';
import * as ed from './model/editor';
import { repeatRoom, type Song } from './model/song';
import { IconButton, KeyPicker, MenuItem, Sheet, TempoField, toTempo } from './ui';

const AUTOSAVE_MS = 800;
const MODIFIERS = ['m', '7', 'maj7', 'sus4', 'dim'];

export function Editor({ song: start, waiting, onSave }: { song: Song; waiting: boolean; onSave: (song: Song) => void }) {
  const [state, setState] = useState(() => ed.open(start));
  const [saved, setSaved] = useState(state.song);
  /** Chords being typed on a keyboard, not yet in the song. */
  const [draft, setDraft] = useState<string | null>(null);
  const [sheet, setSheet] = useState<'key' | number | null>(null);
  const { song } = state;
  const room = repeatRoom(song.lines.map((line) => (line.bars.length ? line : { ...line, bars: [[]] })));

  const settle = (now: ed.Editor) => (draft === null ? now : ed.typeBar(now, draft));
  const edit = (change: (now: ed.Editor) => ed.Editor) => { setState(change(settle(state))); setDraft(null); };

  /** False when there was nothing new to save. */
  const save = () => {
    const final = settle(state).song;
    if (final === saved) return false;
    onSave({ ...final, name: final.name.trim() || start.name });
    setSaved(final);
    return true;
  };
  const latestSave = useRef(save);
  useEffect(() => { latestSave.current = save; });

  useEffect(() => {
    if (song === saved) return;
    const timer = setTimeout(() => latestSave.current(), AUTOSAVE_MS);
    return () => clearTimeout(timer);
  }, [song, saved]);

  // Leaving by any route, including the browser's Back button, keeps the last change.
  useEffect(() => {
    const now = () => { latestSave.current(); };
    // Closing the tab right after a change: the browser's "leave site?" question gives the save time to finish.
    const closing = (e: BeforeUnloadEvent) => { if (latestSave.current()) e.preventDefault(); };
    addEventListener('beforeunload', closing);
    addEventListener('pagehide', now);
    document.addEventListener('visibilitychange', now);
    return () => { removeEventListener('beforeunload', closing); removeEventListener('pagehide', now); document.removeEventListener('visibilitychange', now); now(); };
  }, []);

  const onKey = (e: KeyboardEvent) => {
    const target = e.target as HTMLElement;
    if (sheet !== null || target.closest('input')) return;
    const take = () => e.preventDefault();
    if (e.metaKey || e.ctrlKey) {
      if (e.key.toLowerCase() === 'z' && !e.shiftKey) { take(); if (draft !== null) setDraft(null); else edit(ed.undo); }
      return;
    }
    if (e.altKey) return;
    const pressing = draft === null && target.closest('button:not(.bar)');
    switch (e.key) {
      case 'Enter': if (pressing) return; take(); edit((s) => (e.shiftKey ? ed.addLine(s) : s)); break;
      case ' ': if (pressing) return; take(); if (draft !== null) setDraft(`${draft} `); break;
      case 'ArrowRight': take(); edit((s) => ed.step(s, 1)); break;
      case 'ArrowLeft': take(); edit((s) => ed.step(s, -1)); break;
      case 'ArrowDown': take(); edit((s) => ed.stepLine(s, 1)); break;
      case 'ArrowUp': take(); edit((s) => ed.stepLine(s, -1)); break;
      case 'Backspace': take(); if (draft !== null) setDraft(draft.slice(0, -1) || null); else edit(ed.erase); break;
      case 'Escape': setDraft(null); break;
      default: if (e.key.length === 1) { take(); setDraft((draft ?? '') + e.key); }
    }
  };
  const latestKey = useRef(onKey);
  useEffect(() => { latestKey.current = onKey; });
  useEffect(() => {
    const listen = (e: KeyboardEvent) => latestKey.current(e);
    addEventListener('keydown', listen);
    return () => removeEventListener('keydown', listen);
  }, []);

  const selected = draft === null ? state.bar : ed.typingBar(state);
  const chart = useRef<HTMLElement>(null);
  useEffect(() => { chart.current?.querySelector('.bar.on')?.scrollIntoView({ block: 'nearest' }); }, [state.line, selected, song.lines.length]);

  const unsaved = song !== saved || draft !== null;
  return (
    <main className="page editor">
      <header>
        <div className="song-header">
          <input className="name" aria-label="Song name" placeholder="Song name" value={song.name} onChange={(e) => { const name = e.target.value; edit((s) => ed.setName(s, name)); }} />
          <IconButton name="undo" label="Undo" disabled={!ed.canUndo(state)} onClick={() => edit(ed.undo)} />
          <button type="button" className="primary small" onClick={() => closeTo(go.song(start.id))}>Done</button>
        </div>
        <div className="chips">
          <button type="button" className="chip" onClick={() => setSheet('key')}>{song.key ? `Key ${song.key}` : 'Set key'}</button>
          <button type="button" className="chip" onClick={() => setSheet('key')}>{song.tempo ? `Tempo ${song.tempo}` : 'Set tempo'}</button>
          <span className="quiet">{!unsaved && !waiting ? 'Saved' : !unsaved && !navigator.onLine ? 'Saved on this device' : 'Saving…'}</span>
        </div>
      </header>

      <article ref={chart}>
        {song.lines.map((line, l) => {
          const on = l === state.line;
          const bars = line.bars.length ? line.bars : [[]];
          return (
            <section key={line.id} className="line">
              {line.section.trim() && <h2>{line.section}</h2>}
              <div className="line-row">
                <BarRows bars={on && selected === bars.length ? [...bars, []] : bars} size={innerWidth < 700 ? 23 : 28} repeat={line.repeat} room={room} selected={on ? selected : -1} draft={on ? draft : null} onPick={(b) => edit((s) => ed.select(s, l, b))} />
                <IconButton name="more" label={`Line ${l + 1} options`} onClick={() => setSheet(l)} />
              </div>
              <input className="lyrics" aria-label={`Lyrics for line ${l + 1}`} placeholder="Add lyrics" value={line.lyrics} onChange={(e) => { const text = e.target.value; edit((s) => ed.setLyrics(s, l, text)); }} />
            </section>
          );
        })}
      </article>

      <ChordPad state={state} edit={edit} />

      {sheet === 'key' && <KeyAndTempo song={song} onClose={() => setSheet(null)} onDone={(key, tempo) => { setSheet(null); edit((s) => ed.setKeyAndTempo(s, key, tempo)); }} />}
      {typeof sheet === 'number' && song.lines[sheet] && (
        <LineSheet index={sheet} state={state} edit={edit} onClose={() => setSheet(null)} />
      )}
    </main>
  );
}

type Edit = (change: (now: ed.Editor) => ed.Editor) => void;

function ChordPad({ state, edit }: { state: ed.Editor; edit: Edit }) {
  const inKey = chordsInKey(state.song.key);
  const [other, setOther] = useState(false);
  // A bass note can be any note; afterwards the pad goes back to what it was showing.
  const all = other || state.bassNext || inKey.length === 0;
  return (
    <footer className="dock">
      <div className="pad">
        <div className={`grid ${all ? 'all-notes' : 'in-key'}`}>
          {(all ? [...ROOTS, '%'] : inKey).map((label) => (
            <button type="button" key={label} className="key" aria-label={label === '%' ? 'Repeat the bar before' : undefined} onClick={() => edit((s) => ed.chord(s, label))}>{label}</button>
          ))}
          {inKey.length > 0 && <button type="button" className="key plain" onClick={() => (state.bassNext ? edit(ed.toggleBass) : setOther(!other))}>{all ? 'In key' : 'Other'}</button>}
        </div>
        <div className="grid six">
          {MODIFIERS.map((mod) => <button type="button" key={mod} className="key soft" onClick={() => edit((s) => ed.modify(s, mod))}>{mod}</button>)}
          <button type="button" className="key soft" aria-label="Bass note" aria-pressed={state.bassNext} onClick={() => edit(ed.toggleBass)}>/</button>
        </div>
        <div className="pad-actions">
          <button type="button" className="key plain" aria-pressed={state.sameBar} onClick={() => edit(ed.toggleSameBar)}>Add to same bar</button>
          <button type="button" className="key plain" onClick={() => edit(ed.addLine)}>New line</button>
          <IconButton name="erase" label="Erase" onClick={() => edit(ed.erase)} />
        </div>
        <p className="typing-hint">You can also type chords. <kbd>Enter</kbd> keeps the bar, <kbd>Shift</kbd> <kbd>Enter</kbd> starts a new line.</p>
      </div>
    </footer>
  );
}

function KeyAndTempo({ song, onClose, onDone }: { song: Song; onClose: () => void; onDone: (key: string, tempo: number | null) => void }) {
  const [key, setKey] = useState(song.key);
  const [tempo, setTempo] = useState(song.tempo ? String(song.tempo) : '');
  return (
    <Sheet title="Key and tempo" onClose={onClose}>
      <form onSubmit={(e) => { e.preventDefault(); onDone(key, toTempo(tempo)); }}>
        <KeyPicker value={key} onChange={setKey} />
        <p className="quiet">This sets which chords the pad offers. The chords you’ve written stay the same.</p>
        <TempoField value={tempo} onChange={setTempo} />
        <button type="submit" className="primary">Done</button>
      </form>
    </Sheet>
  );
}

function LineSheet({ index, state, edit, onClose }: { index: number; state: ed.Editor; edit: Edit; onClose: () => void }) {
  const line = state.song.lines[index];
  const then = (change: (now: ed.Editor, index: number) => ed.Editor) => () => { onClose(); edit((s) => change(s, index)); };
  return (
    <Sheet title={`Line ${index + 1}`} onClose={onClose}>
      <label className="field">Section name
        <input placeholder="Verse, Chorus, Bridge" value={line.section} onChange={(e) => { const text = e.target.value; edit((s) => ed.setSection(s, index, text)); }} onKeyDown={(e) => { if (e.key === 'Enter') onClose(); }} />
      </label>
      <div className="repeat">
        <b>Play this line</b>
        <IconButton name="remove" label="Fewer times" className="filled" onClick={() => edit((s) => ed.setRepeat(s, index, line.repeat - 1))} />
        <span aria-live="polite">{line.repeat === 1 ? 'once' : `${line.repeat} times`}</span>
        <IconButton name="add" label="More times" className="filled" onClick={() => edit((s) => ed.setRepeat(s, index, line.repeat + 1))} />
      </div>
      <MenuItem onClick={then(ed.duplicateLine)}>Duplicate line</MenuItem>
      <MenuItem onClick={then(ed.insertAbove)}>Insert line above</MenuItem>
      <MenuItem danger onClick={then(ed.deleteLine)}>Delete line</MenuItem>
    </Sheet>
  );
}
