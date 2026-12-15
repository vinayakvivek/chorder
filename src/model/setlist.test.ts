import { expect, test } from 'vitest';
import { keySteps } from './chord';
import { moveSong, setFromData, setKey, setToData, songsIn, toggleSong, type SetList } from './setlist';
import { newSong, paginate, type Song } from './song';

const song = (id: string, key: string): Song => ({ ...newSong(id, key, null), id, lines: [{ ...newSong('', '', null).lines[0], bars: [[key || 'C']] }] });
const grace = song('grace', 'G');
const sun = song('sun', 'Am');
const plain = song('plain', '');
const set = (...ids: string[]): SetList => ({ id: 's', name: 'Gig', updatedAt: 1, songs: ids.map((id) => ({ id, key: '' })) });
const ids = (s: SetList) => s.songs.map((x) => x.id).join(' ');

test('counts the steps between two keys', () => {
  expect(keySteps('G', 'A')).toBe(2);
  expect(keySteps('Am', 'G')).toBe(10);
  expect(keySteps('', 'G')).toBe(0);
  expect(keySteps('G', '')).toBe(0);
});

test('shows the songs of a set in order and in their set keys', () => {
  const shown = songsIn(setKey(setKey(set('sun', 'grace'), grace, 'A'), sun, 'C'), [grace, sun]);
  expect(shown.map((s) => [s.id, s.key, s.lines[0].bars[0][0]])).toEqual([['sun', 'Cm', 'Cm'], ['grace', 'A', 'A']]);
  expect(grace.key).toBe('G');
});

test('the set key holds when the saved song changes key', () => {
  const s = setKey(set('grace'), grace, 'A');
  expect(songsIn(s, [song('grace', 'C')])[0].key).toBe('A');
});

test('choosing the song’s own key follows the saved song again', () => {
  expect(setKey(setKey(set('grace'), grace, 'A'), grace, 'G').songs).toEqual([{ id: 'grace', key: '' }]);
});

test('leaves out songs that were deleted, and copes with songs that have no key', () => {
  expect(songsIn(set('gone', 'plain'), [plain]).map((s) => s.id)).toEqual(['plain']);
});

test('adds a song to the end, or takes it out', () => {
  expect(ids(toggleSong(set('a', 'b'), 'c'))).toBe('a b c');
  expect(ids(toggleSong(set('a', 'b'), 'a'))).toBe('b');
});

test('moves a song to another song’s place', () => {
  expect(ids(moveSong(set('a', 'b', 'c', 'd'), 'a', 'c'))).toBe('b c a d');
  expect(ids(moveSong(set('a', 'b', 'c', 'd'), 'd', 'b'))).toBe('a d b c');
  expect(ids(moveSong(set('a', 'b'), 'a', 'a'))).toBe('a b');
});

test('saves and reads back, and copes with broken data', () => {
  const s = setKey(set('grace', 'sun'), grace, 'A');
  expect(setToData(s)).toEqual({ name: 'Gig', songs: [{ id: 'grace', key: 'A' }, { id: 'sun', key: '' }], serverTimestamp: 1 });
  expect(setFromData('s', setToData(s))).toEqual(s);
  expect(setFromData('x', { songs: [{}, { id: 'a' }] })).toEqual({ id: 'x', name: '', songs: [{ id: 'a', key: '' }], updatedAt: 0 });
});

test('fills a page before starting the next, never splitting a line', () => {
  expect(paginate([40, 50, 50, 50], 150)).toEqual([[0, 1, 2], [3]]);
  expect(paginate([100, 100], 150)).toEqual([[0], [1]]);
  expect(paginate([50, 400, 50], 150)).toEqual([[0], [1], [2]]);
  expect(paginate([], 150)).toEqual([[]]);
});
