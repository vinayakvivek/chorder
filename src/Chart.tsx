import { useEffect, useState } from 'react';
import { barsPerRow, chordsOf, type Bar, type Line } from './model/song';
import { useSize } from './ui';

const FONT = '"Atkinson Hyperlegible Next Variable", sans-serif';
const GAP = 10;
const pen = document.createElement('canvas').getContext('2d')!;

/** Bars holding several chords use smaller type. */
const scaleFor = (count: number) => (count > 2 ? 0.7 : count === 2 ? 0.78 : 1);

function roomNeeded(bar: Bar, size: number) {
  const chords = chordsOf(bar);
  pen.font = `700 ${size * scaleFor(chords.length)}px ${FONT}`;
  return chords.reduce((sum, chord) => sum + pen.measureText(chord).width, 0) + GAP * (chords.length + 1);
}

/** Measuring text only works once its font has arrived. */
function useFontReady() {
  const [ready, setReady] = useState(() => document.fonts.check(`700 20px ${FONT}`));
  useEffect(() => { if (!ready) document.fonts.load(`700 20px ${FONT}`).finally(() => setReady(true)); }, [ready]);
  return ready;
}

interface Props {
  bars: Bar[];
  size: number;
  /** How often the line is played, shown after its last bar in the space `repeatRoom` gives. */
  repeat?: number;
  room?: number;
  selected?: number;
  /** Text being typed into the selected bar. */
  draft?: string | null;
  /** Makes the bars editable. */
  onPick?: (bar: number) => void;
}

/** One line of the chart: bar lines with the chords centred between them. */
export function BarRows({ bars, size, repeat = 1, room = 0, selected = -1, draft = null, onPick }: Props) {
  const [ref, { width }] = useSize<HTMLDivElement>();
  useFontReady();
  const perRow = width ? barsPerRow(bars.map((bar, i) => roomNeeded(i === selected && draft !== null ? [draft] : bar, size)), width - room * size) : 4;
  return (
    <div ref={ref} className="bars" style={{ gridTemplateColumns: `repeat(${perRow}, 1fr)`, fontSize: size, paddingRight: `${room}em` }}>
      {bars.map((bar, i) => {
        const chords = chordsOf(bar);
        const on = i === selected;
        const ends = i % perRow === perRow - 1 || i === bars.length - 1;
        const inside = on && draft !== null
          ? <span className="block" style={{ fontSize: `${scaleFor(chordsOf([draft]).length)}em` }}><span className="draft">{draft}</span></span>
          : <span className="block" style={{ fontSize: `${scaleFor(chords.length)}em` }}>{chords.map((chord, c) => <span key={c}>{chord}</span>)}</span>;
        const times = repeat > 1 && i === bars.length - 1 && <b className="times">×{repeat}</b>;
        const className = `bar${ends ? ' ends' : ''}${on ? ' on' : ''}`;
        return onPick
          ? <button type="button" key={i} className={className} aria-pressed={on} aria-label={`Bar ${i + 1}, ${chords.join(' ') || 'empty'}${times ? `, line played ${repeat} times` : ''}`} onClick={() => onPick(i)}>{inside}{times}</button>
          : <div key={i} className={className}>{inside}{times}</div>;
      })}
    </div>
  );
}

/** The lyrics under a line. A line with no bars has its repeat here instead. */
export const Words = ({ line: { bars, lyrics, repeat } }: { line: Line }) => {
  const times = !bars.length && repeat > 1;
  return (lyrics.trim() || times) && <p><span>{lyrics}</span>{times && <b>×{repeat}</b>}</p>;
};
