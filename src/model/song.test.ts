import { describe, expect, test } from 'vitest';
import { barsPerRow, chordsOf, newLine, repeatRoom, songAsText, songFromData, songToData, transposed, type Song } from './song';

const label = (s: string) => ({ label: s });

/** What the 2020 website and the Android app write. */
const saved = {
  name: 'Amazing Grace',
  lines: [{
    bars: [{ chords: [label('G'), label(''), label('C D'), label('')] }, { chords: [label('%')] }],
    repeatCount: 2, lyrics: 'Amazing grace', showLyrics: true, section: 'Verse',
  }],
  scale: label('G'), tempo: 80, serverTimestamp: 1609180000000,
};

test('reads a saved song', () => {
  const s = songFromData('id1', saved);
  expect(s).toMatchObject({ id: 'id1', name: 'Amazing Grace', key: 'G', tempo: 80, updatedAt: 1609180000000 });
  expect(chordsOf(s.lines[0].bars[0])).toEqual(['G', 'C', 'D']);
  expect(s.lines[0]).toMatchObject({ repeat: 2, lyrics: 'Amazing grace', section: 'Verse' });
});

test('saving an untouched song changes nothing', () => {
  expect(songToData(songFromData('id1', saved))).toEqual(saved);
});

test('writes every field the app reads, even for an empty bar', () => {
  const song: Song = { id: 'a', name: 'S', key: '', tempo: null, updatedAt: 5, lines: [newLine()] };
  expect(songToData(song)).toEqual({
    name: 'S', scale: label(''), tempo: null, serverTimestamp: 5,
    lines: [{ bars: [{ chords: [label('')] }], repeatCount: 1, lyrics: '', showLyrics: false, section: '' }],
  });
});

test('copes with missing and invalid fields from old songs', () => {
  const s = songFromData('x', { name: 'Old', lines: [{ bars: null, repeatCount: NaN }], tempo: NaN });
  expect(s).toMatchObject({ key: '', tempo: null, updatedAt: 0 });
  expect(s.lines[0]).toMatchObject({ bars: [], repeat: 1, lyrics: '', section: '' });
  expect(songFromData('y', {}).lines).toEqual([]);
});

test('transposing moves the chords and the key', () => {
  const s = transposed(songFromData('id1', saved), 2);
  expect(s.key).toBe('A');
  expect(chordsOf(s.lines[0].bars[0])).toEqual(['A', 'D', 'E']);
  expect(chordsOf(s.lines[0].bars[1])).toEqual(['%']);
});

test('writes a song as plain text', () => {
  const s = songFromData('id1', saved);
  s.lines.push({ ...s.lines[0], id: 'b', section: '', lyrics: '', repeat: 1 });
  expect(songAsText(s)).toBe('Amazing Grace\nKey G, tempo 80\n\nVerse\n| G C D | % | x2\nAmazing grace\n\n| G C D | % |\n');
});

test('fits four bars per row, or fewer when chords need the room', () => {
  expect(barsPerRow([20, 80], 350)).toBe(4);
  expect(barsPerRow([20, 120], 350)).toBe(2);
  expect(barsPerRow([200], 350)).toBe(1);
  expect(barsPerRow([], 350)).toBe(4);
});

describe('room for repeats', () => {
  const song = (...times: number[]) => times.map((repeat) => ({ ...newLine(), repeat }));
  test('is left beside every line, so bars stay lined up, only when some line repeats', () => {
    expect(repeatRoom(song(1, 1))).toBe(0);
    expect(repeatRoom(song(1, 3))).toBeGreaterThan(1);
    expect(repeatRoom(song(2, 10))).toBeGreaterThan(repeatRoom(song(2, 9)));
  });
  test('is not needed by a line with no bars, whose repeat sits with its words', () => {
    expect(repeatRoom([{ ...newLine(), bars: [], repeat: 2 }])).toBe(0);
  });
});
