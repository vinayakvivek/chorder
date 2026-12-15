import { expect, test } from 'vitest';
import * as ed from './editor';
import type { Editor } from './editor';
import { chordsOf, newLine, type Line } from './song';

const line = (bars: string[], rest: Partial<Line> = {}): Line => ({ ...newLine(), bars: bars.map((b) => b.split(' ')), ...rest });
const editor = (...lines: Line[]) => ed.open({ id: 's', name: 'Song', key: 'G', tempo: null, updatedAt: 0, lines });
const chart = (e: Editor) => e.song.lines.map((l) => l.bars.map((b) => chordsOf(b).join(' ') || '_').join('|')).join(' / ');

/** Applies edits left to right: run(editor(), [ed.chord, 'G'], [ed.modify, '7']) */
type Step = [(e: Editor, ...args: any[]) => Editor, ...unknown[]];
const run = (e: Editor, ...steps: Step[]) => steps.reduce((now, [f, ...args]) => f(now, ...args), e);

test('a new song opens with one empty bar ready to fill', () => {
  expect(chart(editor())).toBe('_');
  expect(chart(run(editor(), [ed.chord, 'G'], [ed.chord, 'Am']))).toBe('G|Am');
});

test('opening a song is not a change', () => {
  expect(ed.canUndo(editor())).toBe(false);
  expect(ed.canUndo(ed.chord(editor(), 'G'))).toBe(true);
});

test('a chord replaces the selected bar and the next one goes in the next bar', () => {
  expect(chart(run(editor(line(['G', 'Em', 'F', 'G'])), [ed.select, 0, 1], [ed.chord, 'C'], [ed.chord, 'D']))).toBe('G|C|D|G');
});

test('modifiers change the chord just added and toggle off', () => {
  const e = ed.chord(editor(), 'G');
  expect(chart(run(e, [ed.modify, 'm']))).toBe('Gm');
  expect(chart(run(e, [ed.modify, 'm'], [ed.modify, '7']))).toBe('Gm7');
  expect(chart(run(e, [ed.modify, 'm'], [ed.modify, '7'], [ed.modify, 'm']))).toBe('G7');
  expect(chart(run(e, [ed.modify, '7'], [ed.modify, 'sus4']))).toBe('Gsus4');
  expect(chart(run(e, [ed.modify, 'sus4'], [ed.modify, 'sus4']))).toBe('G');
  expect(chart(ed.modify(editor(line(['%'])), '7'))).toBe('%');
});

test('slash sets the bass note and keeps the quality', () => {
  const e = run(editor(), [ed.chord, 'D'], [ed.modify, '7'], [ed.toggleBass], [ed.chord, 'F#dim']);
  expect(chart(e)).toBe('D7/F#');
  expect(e.bassNext).toBe(false);
});

test('add to same bar puts two chords in one bar', () => {
  expect(chart(run(editor(), [ed.chord, 'G'], [ed.toggleSameBar], [ed.chord, 'C'], [ed.chord, 'D']))).toBe('G C|D');
});

test('erase removes the last chord, then the bar, then the line', () => {
  let e = ed.select(editor(line(['G']), line(['C', 'D E'])), 1, 1);
  const seen = [];
  for (let i = 0; i < 5; i++) { e = ed.erase(e); seen.push(chart(e)); }
  expect(seen).toEqual(['G / C|D', 'G / C|_', 'G / C', 'G / _', 'G']);
  expect(chart(ed.erase(editor()))).toBe('_');
});

test('a new line starts below the selected one', () => {
  expect(chart(run(editor(line(['G']), line(['D'])), [ed.addLine], [ed.chord, 'C']))).toBe('G / C / D');
});

test('inserting a line above keeps lyrics and repeats with their own chords', () => {
  const e = ed.insertAbove(editor(line(['C'], { lyrics: 'first', repeat: 2 }), line(['G'], { lyrics: 'second', repeat: 3 })), 0);
  expect(chart(e)).toBe('_ / C / G');
  expect(e.song.lines.map((l) => [l.lyrics, l.repeat])).toEqual([['', 1], ['first', 2], ['second', 3]]);
});

test('deleting lines keeps the others, and never leaves none', () => {
  const e = ed.deleteLine(ed.select(editor(line(['C']), line(['D']), line(['E'])), 2, 0), 1);
  expect(chart(e)).toBe('C / E');
  expect(e.line).toBe(1);
  expect(chart(ed.deleteLine(editor(line(['C'])), 0))).toBe('_');
});

test('duplicating a line gives the copy its own identity', () => {
  const e = ed.duplicateLine(editor(line(['C'], { repeat: 2 })), 0);
  expect(chart(e)).toBe('C / C');
  expect(e.song.lines[1].repeat).toBe(2);
  expect(e.song.lines[0].id).not.toBe(e.song.lines[1].id);
});

test('undo steps back through edits, and typing counts as one step', () => {
  const e = run(editor(), [ed.chord, 'G'], [ed.chord, 'C'], [ed.modify, '7']);
  expect(chart(ed.undo(e))).toBe('G|C');
  expect(chart(run(e, [ed.undo], [ed.undo], [ed.undo], [ed.undo]))).toBe('_');
  const typed = run(editor(), [ed.setLyrics, 0, 'A'], [ed.setLyrics, 0, 'Am']);
  expect(typed.song.lines[0]).toMatchObject({ lyrics: 'Am', showLyrics: true });
  expect(ed.undo(typed).song.lines[0].lyrics).toBe('');
});

test('repeat stays between one and ten', () => {
  expect(ed.setRepeat(editor(), 0, 0).song.lines[0].repeat).toBe(1);
  expect(ed.setRepeat(editor(), 0, 11).song.lines[0].repeat).toBe(10);
});

test('typed chords fill one bar after another, like the chord pad', () => {
  const e = run(editor(), [ed.typeBar, 'g c'], [ed.typeBar, 'am7'], [ed.typeBar, 'd/f#']);
  expect(chart(e)).toBe('G C|Am7|D/F#');
  expect(chart(ed.typeBar(ed.select(editor(line(['G', 'C'])), 0, 1), 'em'))).toBe('G|Em');
});

test('stepping past either end changes nothing', () => {
  expect(ed.step(editor(line(['G'])), 1)).toMatchObject({ line: 0, bar: 0 });
  expect(ed.step(editor(line(['G'])), -1)).toMatchObject({ line: 0, bar: 0 });
});

test('stepping moves between lines without changing the song', () => {
  const e = ed.select(editor(line(['G', 'C']), line(['D'])), 1, 0);
  expect(ed.step(e, -1)).toMatchObject({ line: 0, bar: 1 });
  expect(ed.canUndo(ed.step(e, -1))).toBe(false);
  expect(ed.stepLine(ed.select(e, 0, 1), 1)).toMatchObject({ line: 1, bar: 0 });
  expect(ed.stepLine(e, 1)).toMatchObject({ line: 1, bar: 0 });
});
