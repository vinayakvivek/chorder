/** The twelve notes, spelled the same way in the Android app. */
export const NOTES = ['A', 'B♭', 'B', 'C', 'C#', 'D', 'E♭', 'E', 'F', 'F#', 'G', 'G#'];

/** Starts at C, the order people say the notes in. */
export const ROOTS = [...NOTES.slice(3), ...NOTES.slice(0, 3)];

const LETTERS: Record<string, number> = { A: 0, B: 2, C: 3, D: 5, E: 7, F: 8, G: 10 };
const CHORD = /^([A-Ga-g][#♯♭b]?)((?:maj|min|dim|aug|sus|add|alt|m|M|°|ø|[0-9+#♯♭b()-]|\/[0-9])*)(?:\/([A-Ga-g][#♯♭b]?))?$/;

export interface Chord { root: string; quality: string; bass?: string }

const tidyNote = (note: string) => note[0].toUpperCase() + (note[1] ? ('#♯'.includes(note[1]) ? '#' : '♭') : '');

const noteIndex = (note: string) => LETTERS[note[0]] + (note[1] === '#' ? 1 : note[1] === '♭' ? -1 : 0);
const around = (steps: number) => ((steps % 12) + 12) % 12;
const shiftNote = (note: string, steps: number) => NOTES[around(noteIndex(note) + steps)];

/** Null for anything that isn't a chord: repeat marks, rests, words. */
export function parseChord(text: string): Chord | null {
  const m = CHORD.exec(text.trim());
  return m && { root: tidyNote(m[1]), quality: m[2], bass: m[3] ? tidyNote(m[3]) : undefined };
}

export const chordText = (c: Chord) => c.root + c.quality + (c.bass ? `/${c.bass}` : '');

/** One label may hold several chords, separated by spaces or commas. */
export const splitLabel = (label: string) => label.split(/[ ,]+/).filter(Boolean);

export function transposeLabel(label: string, steps: number): string {
  if (steps % 12 === 0) return label;
  return splitLabel(label).map((text) => {
    const c = parseChord(text);
    return c ? chordText({ ...c, root: shiftNote(c.root, steps), bass: c.bass && shiftNote(c.bass, steps) }) : text;
  }).join(' ');
}

/** How far up to go from one key to reach another; 0 when either isn't a key. */
export function keySteps(from: string, to: string): number {
  const [a, b] = [parseChord(from), parseChord(to)];
  return a && b ? around(noteIndex(b.root) - noteIndex(a.root)) : 0;
}

const MAJOR: [number, string][] = [[0, ''], [2, 'm'], [4, 'm'], [5, ''], [7, ''], [9, 'm'], [11, 'dim']];
const MINOR: [number, string][] = [[0, 'm'], [2, 'dim'], [3, ''], [5, 'm'], [7, 'm'], [8, ''], [10, '']];

/** The seven chords that belong to a key such as "G" or "Am". */
export function chordsInKey(key: string): string[] {
  const tonic = parseChord(key);
  if (!tonic) return [];
  const minor = tonic.quality.startsWith('m') && !tonic.quality.startsWith('maj');
  return (minor ? MINOR : MAJOR).map(([steps, quality]) => shiftNote(tonic.root, steps) + quality);
}

/** "am7 d/f#" typed on a keyboard becomes ["Am7", "D/F#"]. */
export const tidyTyped = (text: string) => splitLabel(text).map((t) => { const c = parseChord(t); return c ? chordText(c) : t; });
