import { chordText, parseChord, tidyTyped } from './chord';
import { chordsOf, newLine, type Line, type Song } from './song';

/** The whole editor as a value: every edit returns a new one. The Android app follows the same rules. */
export interface Editor {
  song: Song;
  line: number;
  bar: number;
  /** The selected bar was just written, so the next chord belongs in the following bar. */
  fresh: boolean;
  /** The next chord becomes the bass note of the one just added. */
  bassNext: boolean;
  /** The next chord joins the selected bar. */
  sameBar: boolean;
  past: { song: Song; line: number; bar: number }[];
  typing?: string;
}

const MAX_UNDO = 100;
const at = (song: Song, line = 0, bar = 0): Editor => ({ song, line, bar, fresh: false, bassNext: false, sameBar: false, past: [] });

export const open = (song: Song) => at(song.lines.length ? song : { ...song, lines: [newLine()] });
export const canUndo = (e: Editor) => e.past.length > 0;

const barsIn = (e: Editor) => e.song.lines[e.line].bars;
export const selectedChords = (e: Editor) => chordsOf(barsIn(e)[e.bar]);
const lastChord = (e: Editor) => parseChord(selectedChords(e).at(-1) ?? '');

/** `typing` groups consecutive keystrokes in one field into a single undo step. */
function edit(e: Editor, song: Song, to: { line?: number; bar?: number; fresh?: boolean; typing?: string } = {}): Editor {
  const { line = e.line, bar = e.bar, fresh = e.fresh, typing } = to;
  const past = typing && typing === e.typing ? e.past : [...e.past, { song: e.song, line: e.line, bar: e.bar }].slice(-MAX_UNDO);
  return { ...at(song, line, bar), fresh, past, typing };
}

const withLine = (song: Song, index: number, change: Partial<Line>): Song =>
  ({ ...song, lines: song.lines.map((l, i) => (i === index ? { ...l, ...change } : l)) });

function withBar(e: Editor, index: number, chords: string[]): Song {
  const bars = [...barsIn(e)];
  while (bars.length <= index) bars.push([]);
  bars[index] = chords;
  return withLine(e.song, e.line, { bars });
}

export const select = (e: Editor, line: number, bar: number): Editor => ({ ...at(e.song, line, bar), past: e.past });

export function chord(e: Editor, label: string): Editor {
  const chords = selectedChords(e);
  if (e.bassNext) {
    const last = lastChord(e);
    const bass = parseChord(label)?.root;
    if (last && bass) return edit(e, withBar(e, e.bar, [...chords.slice(0, -1), chordText({ ...last, bass })]), { fresh: true });
  }
  if (e.sameBar && chords.length) return edit(e, withBar(e, e.bar, [...chords, label]), { fresh: true });
  const bar = typingBar(e);
  return edit(e, withBar(e, bar, [label]), { bar, fresh: true });
}

const MINOR: Record<string, string> = { '': 'm', m: '', 7: 'm7', m7: '7' };
const SEVENTH: Record<string, string> = { '': '7', 7: '', m: 'm7', m7: 'm' };

export function modify(e: Editor, mod: string): Editor {
  const last = lastChord(e);
  if (!last) return e;
  const quality = mod === 'm' ? MINOR[last.quality] ?? 'm' : mod === '7' ? SEVENTH[last.quality] ?? '7' : last.quality === mod ? '' : mod;
  return edit(e, withBar(e, e.bar, [...selectedChords(e).slice(0, -1), chordText({ ...last, quality })]), { fresh: true });
}

export const toggleBass = (e: Editor): Editor => (lastChord(e) ? { ...e, bassNext: !e.bassNext, sameBar: false } : e);
export const toggleSameBar = (e: Editor): Editor => (selectedChords(e).length ? { ...e, sameBar: !e.sameBar, bassNext: false } : e);

export function erase(e: Editor): Editor {
  const chords = selectedChords(e);
  const { lines } = e.song;
  if (chords.length) return edit(e, withBar(e, e.bar, chords.slice(0, -1)), { fresh: true });
  if (barsIn(e).length > 1) {
    return edit(e, withLine(e.song, e.line, { bars: barsIn(e).filter((_, i) => i !== e.bar) }), { bar: Math.max(0, e.bar - 1), fresh: true });
  }
  if (lines.length > 1) {
    const rest = lines.filter((_, i) => i !== e.line);
    const line = Math.max(0, e.line - 1);
    return edit(e, { ...e.song, lines: rest }, { line, bar: Math.max(0, rest[line].bars.length - 1), fresh: true });
  }
  return e;
}

const insert = (e: Editor, index: number, line: Line) =>
  edit(e, { ...e.song, lines: e.song.lines.toSpliced(index, 0, line) }, { line: index, bar: 0, fresh: false });

export const addLine = (e: Editor) => insert(e, e.line + 1, newLine());
export const insertAbove = (e: Editor, index: number) => insert(e, index, newLine());
export const duplicateLine = (e: Editor, index: number) => insert(e, index + 1, { ...e.song.lines[index], id: newLine().id });

export function deleteLine(e: Editor, index: number): Editor {
  const rest = e.song.lines.filter((_, i) => i !== index);
  if (!rest.length) rest.push(newLine());
  const line = Math.min(index < e.line ? e.line - 1 : e.line, rest.length - 1);
  return edit(e, { ...e.song, lines: rest }, { line, bar: index === e.line ? 0 : e.bar, fresh: false });
}

export function undo(e: Editor): Editor {
  const step = e.past.at(-1);
  return step ? { ...at(step.song, step.line, step.bar), past: e.past.slice(0, -1) } : e;
}

/** The bar that typed chords will land in. May be one past the end of the line. */
export const typingBar = (e: Editor) => (e.fresh && selectedChords(e).length ? e.bar + 1 : e.bar);

/** Writes chords typed on a keyboard, "g c" or "am7", into a bar. */
export function typeBar(e: Editor, text: string): Editor {
  const bar = typingBar(e);
  return edit(e, withBar(e, bar, tidyTyped(text)), { bar, fresh: true });
}

/** Moves to the next or previous bar, across lines. */
export function step(e: Editor, by: 1 | -1): Editor {
  const { lines } = e.song;
  const bar = e.bar + by;
  if (bar >= 0 && bar < barsIn(e).length) return select(e, e.line, bar);
  const next = lines[e.line + by];
  return next ? select(e, e.line + by, by > 0 ? 0 : Math.max(0, next.bars.length - 1)) : select(e, e.line, e.bar);
}

export function stepLine(e: Editor, by: 1 | -1): Editor {
  const line = e.line + by;
  const target = e.song.lines[line];
  return target ? select(e, line, Math.min(e.bar, Math.max(0, target.bars.length - 1))) : e;
}

export const setLyrics = (e: Editor, i: number, lyrics: string) =>
  edit(e, withLine(e.song, i, { lyrics, showLyrics: lyrics.trim() !== '' }), { typing: `lyrics-${e.song.lines[i].id}` });
export const setSection = (e: Editor, i: number, section: string) =>
  edit(e, withLine(e.song, i, { section }), { typing: `section-${e.song.lines[i].id}` });
export const setRepeat = (e: Editor, i: number, times: number) =>
  edit(e, withLine(e.song, i, { repeat: Math.min(10, Math.max(1, times)) }));
export const setName = (e: Editor, name: string) => edit(e, { ...e.song, name }, { typing: 'name' });
export const setKeyAndTempo = (e: Editor, key: string, tempo: number | null) =>
  (key === e.song.key && tempo === e.song.tempo ? e : edit(e, { ...e.song, key, tempo }));
