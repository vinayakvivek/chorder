import { splitLabel, transposeLabel } from './chord';

/** One measure: its saved labels, blanks included, so untouched bars save unchanged. */
export type Bar = string[];

export interface Line {
  /** Only tells lines apart on screen; never saved. */
  id: string;
  bars: Bar[];
  lyrics: string;
  /** Kept for songs written by the 2020 website. */
  showLyrics: boolean;
  repeat: number;
  /** "Verse", "Chorus"... */
  section: string;
}

export interface Song { id: string; name: string; lines: Line[]; key: string; tempo: number | null; updatedAt: number }

export const chordsOf = (bar: Bar | undefined) => (bar ?? []).flatMap(splitLabel);

export const newLine = (): Line => ({ id: crypto.randomUUID(), bars: [[]], lyrics: '', showLyrics: false, repeat: 1, section: '' });

export const newSong = (name: string, key: string, tempo: number | null): Song =>
  ({ id: crypto.randomUUID(), name: name.trim(), lines: [newLine()], key, tempo, updatedAt: 0 });

/** The layout stored in Firestore. The Android app reads and writes the same one. */
export const songToData = (song: Song) => ({
  name: song.name,
  lines: song.lines.map((line) => ({
    bars: line.bars.map((bar) => ({ chords: (bar.length ? bar : ['']).map((label) => ({ label })) })),
    repeatCount: line.repeat,
    lyrics: line.lyrics,
    showLyrics: line.showLyrics,
    section: line.section,
  })),
  scale: { label: song.key },
  tempo: song.tempo,
  serverTimestamp: song.updatedAt,
});

const items = (value: any): any[] => (Array.isArray(value) ? value : []);
const text = (value: any): string => (typeof value === 'string' ? value : '');
const positive = (value: any): number | null => (value > 0 ? Math.trunc(value) : null);

export const songFromData = (id: string, data: any): Song => ({
  id,
  name: text(data.name),
  lines: items(data.lines).map((line, i) => ({
    id: `saved-${i}`,
    bars: items(line.bars).map((bar) => items(bar.chords).map((c) => text(c.label))),
    lyrics: text(line.lyrics),
    showLyrics: line.showLyrics === true,
    repeat: positive(line.repeatCount) ?? 1,
    section: text(line.section),
  })),
  key: text(data.scale?.label),
  tempo: positive(data.tempo),
  updatedAt: positive(data.serverTimestamp) ?? 0,
});

export const transposed = (song: Song, steps: number): Song => (steps % 12 === 0 ? song : {
  ...song,
  key: transposeLabel(song.key, steps),
  lines: song.lines.map((l) => ({ ...l, bars: l.bars.map((b) => b.map((label) => transposeLabel(label, steps))) })),
});

export const details = ({ key, tempo }: Song) =>
  [key && `Key ${key}`, tempo && `${key ? 'tempo' : 'Tempo'} ${tempo}`].filter(Boolean).join(', ');

export function songAsText(song: Song): string {
  const out = [song.name];
  if (details(song)) out.push(details(song));
  for (const line of song.lines) {
    out.push('');
    if (line.section.trim()) out.push(line.section);
    if (line.bars.length) out.push(`| ${line.bars.map((b) => chordsOf(b).join(' ') || ' ').join(' | ')} |${line.repeat > 1 ? ` x${line.repeat}` : ''}`);
    if (line.lyrics.trim()) out.push(line.lyrics);
  }
  return out.join('\n') + '\n';
}

/** Bars shown side by side: four, or fewer when the widest bar needs more room. */
export function barsPerRow(needed: number[], available: number): number {
  const widest = Math.max(0, ...needed);
  return [4, 2].find((n) => widest <= available / n) ?? 1;
}

/** Shares out blocks, by height, over columns with this much room. A block is never split; one too tall gets a column to itself. */
export function paginate(heights: number[], room: number): number[][] {
  const columns: number[][] = [[]];
  let used = 0;
  heights.forEach((height, i) => {
    if (used > 0 && used + height > room) { columns.push([]); used = 0; }
    columns.at(-1)!.push(i);
    used += height;
  });
  return columns;
}

/** Space to leave beside every line for "×2" after the last bar, in chord heights. The same for a whole song, so its bars line up. */
export function repeatRoom(lines: Line[]): number {
  const most = Math.max(1, ...lines.filter((line) => line.bars.length).map((line) => line.repeat));
  return most === 1 ? 0 : most < 10 ? 1.25 : 1.65;
}
