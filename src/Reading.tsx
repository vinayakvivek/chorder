import { useState } from 'react';
import { closeTo, go, openOver } from './App';
import { BarRows, Words } from './Chart';
import { details, repeatRoom, songAsText, transposed, type Song } from './model/song';
import { ScrollBar } from './ScrollBar';
import { Stage } from './Stage';
import { Icon, IconButton, MenuItem, Sheet, useScreenAwake } from './ui';

interface Props { song: Song; names: string[]; asPage: boolean; onSave: (song: Song) => void; onDelete: (song: Song) => void }

export function Reading({ song: saved, names, asPage, onSave, onDelete }: Props) {
  const [shift, setShift] = useState(0);
  const [scrolling, setScrolling] = useState(false);
  const [paused, setPaused] = useState(false);
  const [menu, setMenu] = useState<'' | 'song' | 'delete'>('');
  const [copied, setCopied] = useState(false);
  const song = transposed(saved, shift);
  const size = innerWidth < 700 ? 25 : 32;
  const room = repeatRoom(song.lines);
  useScreenAwake();

  const copy = async () => {
    await navigator.clipboard.writeText(songAsText(song));
    setCopied(true);
    setTimeout(() => { setCopied(false); setMenu(''); }, 900);
  };

  const duplicate = () => {
    const base = song.name.replace(/ \(\d+\)$/, '');
    let n = 2;
    while (names.includes(`${base} (${n})`)) n++;
    const copy = { ...saved, id: crypto.randomUUID(), name: `${base} (${n})` };
    onSave(copy);
    location.hash = go.song(copy.id);
  };

  if (asPage) return <Stage songs={[song]} onClose={() => closeTo(go.song(saved.id))} />;

  return (
    <main className={`page reading${scrolling ? ' scrolling' : ''}`}>
      <header className="song-header">
        <a className="icon" href={go.songs} aria-label="Back to songs" title="Back to songs"><Icon name="back" /></a>
        <h1>{song.name}</h1>
        <IconButton name="page" label="View as pages" onClick={() => openOver(go.pages(saved.id))} />
        <IconButton name="edit" label="Edit song" onClick={() => openOver(go.edit(saved.id))} />
        <IconButton name="more" label="Song options" onClick={() => setMenu('song')} />
      </header>
      <p className="print-only">{details(song)}</p>

      <article>
        {song.lines.map((line) => (
          <section key={line.id} className="line">
            {line.section.trim() && <h2>{line.section}</h2>}
            {line.bars.length > 0 && <BarRows bars={line.bars} size={size} repeat={line.repeat} room={room} />}
            <Words line={line} />
          </section>
        ))}
      </article>

      {scrolling ? <ScrollBar area={() => document.scrollingElement!} paused={paused} onPause={setPaused} onStop={() => setScrolling(false)} /> : (
        <footer className="dock">
          <div className="dock-inside">
            <IconButton name="remove" label="Key down" className="filled" onClick={() => setShift((shift - 1) % 12)} />
            <button type="button" className="key-now" disabled={shift === 0} onClick={() => setShift(0)}>
              <b>{song.key ? `Key ${song.key}` : shift ? `${shift > 0 ? '+' : '−'}${Math.abs(shift)}` : 'No key'}</b>
              <small>{shift === 0 ? 'as saved' : saved.key ? `reset to ${saved.key}` : 'reset'}</small>
            </button>
            <IconButton name="add" label="Key up" className="filled" onClick={() => setShift((shift + 1) % 12)} />
            <button type="button" className="primary push" onClick={() => { setPaused(false); setScrolling(true); }}><Icon name="down" />Scroll</button>
          </div>
        </footer>
      )}

      {menu === 'song' && (
        <Sheet title={song.name} onClose={() => setMenu('')}>
          <MenuItem detail="In the key on screen" onClick={() => { setMenu(''); setTimeout(print, 50); }}>Print or save as PDF</MenuItem>
          <MenuItem detail="For WhatsApp or notes" onClick={copy}>{copied ? 'Copied' : 'Copy as text'}</MenuItem>
          {shift !== 0 && <MenuItem detail="Replaces the chords in the saved song" onClick={() => { setMenu(''); onSave(song); setShift(0); }}>{song.key ? `Save in key of ${song.key}` : 'Save with these chords'}</MenuItem>}
          <MenuItem onClick={duplicate}>Duplicate song</MenuItem>
          <MenuItem danger onClick={() => setMenu('delete')}>Delete song</MenuItem>
        </Sheet>
      )}
      {menu === 'delete' && (
        <Sheet key="delete" title={`Delete “${song.name}”?`} onClose={() => setMenu('')}>
          <p>This can’t be undone.</p>
          <div className="answers">
            <button type="button" className="text" onClick={() => setMenu('')}>Keep it</button>
            <button type="button" className="text danger" onClick={() => onDelete(saved)}>Delete song</button>
          </div>
        </Sheet>
      )}
    </main>
  );
}
