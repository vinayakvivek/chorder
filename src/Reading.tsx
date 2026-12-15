import { useEffect, useState } from 'react';
import { go } from './App';
import { BarRows } from './Chart';
import { details, songAsText, transposed, type Song } from './model/song';
import { Icon, IconButton, MenuItem, Sheet } from './ui';

interface Props { song: Song; names: string[]; onSave: (song: Song) => void; onDelete: (song: Song) => void }

export function Reading({ song: saved, names, onSave, onDelete }: Props) {
  const [shift, setShift] = useState(0);
  const [scrolling, setScrolling] = useState(false);
  const [menu, setMenu] = useState<'' | 'song' | 'delete'>('');
  const [copied, setCopied] = useState(false);
  const song = transposed(saved, shift);
  const size = innerWidth < 700 ? 25 : 32;
  useScreenAwake();

  const startEditing = () => { location.hash = go.edit(saved.id); history.replaceState({ fromReading: true }, ''); };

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

  return (
    <main className={`page reading${scrolling ? ' scrolling' : ''}`}>
      <header className="song-header">
        <a className="icon" href={go.songs} aria-label="Back to songs" title="Back to songs"><Icon name="back" /></a>
        <h1>{song.name}</h1>
        <IconButton name="edit" label="Edit song" onClick={startEditing} />
        <IconButton name="more" label="Song options" onClick={() => setMenu('song')} />
      </header>
      <p className="print-only">{details(song)}</p>

      <article>
        {song.lines.map((line) => (
          <section key={line.id} className="line">
            {line.section.trim() && <h2>{line.section}</h2>}
            {line.bars.length > 0 && <BarRows bars={line.bars} size={size} />}
            {(line.lyrics.trim() || line.repeat > 1) && <p><span>{line.lyrics}</span>{line.repeat > 1 && <b>×{line.repeat}</b>}</p>}
          </section>
        ))}
      </article>

      {scrolling ? <ScrollBar onStop={() => setScrolling(false)} /> : (
        <footer className="dock">
          <div className="dock-inside">
            <IconButton name="remove" label="Key down" className="filled" onClick={() => setShift((shift - 1) % 12)} />
            <button type="button" className="key-now" disabled={shift === 0} onClick={() => setShift(0)}>
              <b>{song.key ? `Key ${song.key}` : shift ? `${shift > 0 ? '+' : '−'}${Math.abs(shift)}` : 'No key'}</b>
              <small>{shift === 0 ? 'as saved' : saved.key ? `reset to ${saved.key}` : 'reset'}</small>
            </button>
            <IconButton name="add" label="Key up" className="filled" onClick={() => setShift((shift + 1) % 12)} />
            <button type="button" className="primary push" onClick={() => setScrolling(true)}><Icon name="down" />Scroll</button>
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

const SPEED = 'chorder.speed';

function ScrollBar({ onStop }: { onStop: () => void }) {
  const [speed, setSpeed] = useState(() => Number(localStorage.getItem(SPEED)) || 3);
  const [paused, setPaused] = useState(false);
  const change = (by: number) => {
    const next = Math.min(9, Math.max(1, speed + by));
    setSpeed(next);
    localStorage.setItem(SPEED, String(next));
  };

  useEffect(() => {
    if (paused) return;
    let frame = 0;
    let last = performance.now();
    let place = scrollY;
    const tick = (now: number) => {
      // Scrolling by hand wins: carry on from wherever the page was left.
      if (Math.abs(scrollY - place) > 2) place = scrollY;
      place += (speed * 4 * (now - last)) / 1000;
      last = now;
      scrollTo(0, place);
      if (place >= document.documentElement.scrollHeight - innerHeight) setPaused(true);
      else frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [speed, paused]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onStop();
      if (e.key === ' ' && !(e.target as HTMLElement).closest('button')) { e.preventDefault(); setPaused((p) => !p); }
    };
    addEventListener('keydown', onKey);
    return () => removeEventListener('keydown', onKey);
  }, [onStop]);

  return (
    <div className="scroll-bar">
      <IconButton name="remove" label="Scroll slower" onClick={() => change(-1)} />
      <b>Speed {speed}</b>
      <IconButton name="add" label="Scroll faster" onClick={() => change(1)} />
      <button type="button" className="text" onClick={() => setPaused(!paused)}>{paused ? 'Resume' : 'Pause'}</button>
      <button type="button" className="primary small" onClick={onStop}>Stop</button>
    </div>
  );
}

/** Keeps the screen on while a song is open, where the browser allows it. */
function useScreenAwake() {
  useEffect(() => {
    let lock: WakeLockSentinel | undefined;
    let left = false;
    const ask = async () => {
      if (document.hidden) return;
      const next = await navigator.wakeLock?.request('screen').catch(() => undefined);
      if (left) next?.release(); else lock = next;
    };
    ask();
    document.addEventListener('visibilitychange', ask);
    return () => { left = true; lock?.release(); document.removeEventListener('visibilitychange', ask); };
  }, []);
}
