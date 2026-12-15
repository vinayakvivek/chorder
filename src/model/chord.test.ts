import { expect, test } from 'vitest';
import { chordsInKey, parseChord, splitLabel, tidyTyped, transposeLabel } from './chord';

test('reads a chord as root, quality and bass', () => {
  expect(parseChord('F#m7')).toEqual({ root: 'F#', quality: 'm7', bass: undefined });
  expect(parseChord('D/F#')).toEqual({ root: 'D', quality: '', bass: 'F#' });
  expect(parseChord('C6/9')).toEqual({ root: 'C', quality: '6/9', bass: undefined });
});

test('marks, rests and words are not chords', () => {
  for (const text of ['%', '-', '', 'Chorus', 'stop']) expect(parseChord(text)).toBeNull();
});

test('transposes every spelling of a note', () => {
  expect(transposeLabel('E#', 1)).toBe('F#');
  expect(transposeLabel('B#', 1)).toBe('C#');
  expect(transposeLabel('C♭', 1)).toBe('C');
  expect(transposeLabel('F♭', 1)).toBe('F');
  expect(transposeLabel('Bbm7', 2)).toBe('Cm7');
});

test('transposes the bass note with the chord', () => {
  expect(transposeLabel('D/F#', 2)).toBe('E/G#');
});

test('transposes several chords in one label and leaves marks alone', () => {
  expect(transposeLabel('G, Am  D7', -2)).toBe('F Gm C7');
  expect(transposeLabel('%', 3)).toBe('%');
  expect(transposeLabel('Bb', 12)).toBe('Bb');
});

test('splits labels on spaces and commas', () => {
  expect(splitLabel(' G, C  D ')).toEqual(['G', 'C', 'D']);
});

test('lists the chords of a key', () => {
  expect(chordsInKey('G')).toEqual(['G', 'Am', 'Bm', 'C', 'D', 'Em', 'F#dim']);
  expect(chordsInKey('Am')).toEqual(['Am', 'Bdim', 'C', 'Dm', 'Em', 'F', 'G']);
  expect(chordsInKey('')).toEqual([]);
});

test('tidies typed chords', () => {
  expect(tidyTyped('am7')).toEqual(['Am7']);
  expect(tidyTyped('bb  d/f#')).toEqual(['B♭', 'D/F#']);
  expect(tidyTyped('% stop')).toEqual(['%', 'stop']);
  expect(tidyTyped('  ')).toEqual([]);
});
