import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { BarRows, Words } from './Chart';
import { details, paginate, repeatRoom, type Line, type Song } from './model/song';
import { ScrollBar } from './ScrollBar';
import { Icon, IconButton, useScreenAwake, useSize } from './ui';

interface Props {
  /** One song, or a whole set in playing order. */
  songs: Song[];
  start?: number;
  fullScreen?: boolean;
  onSong?: (index: number) => void;
  onClose: () => void;
}

const SWIPE = 45;
/** Widest a scrolling page gets, so bars don't spread thin on big screens. */
const SHEET = 820;
const FORWARD = ['ArrowRight', 'ArrowDown', 'PageDown', ' ', 'Enter'];
const BACK = ['ArrowLeft', 'ArrowUp', 'PageUp', 'Backspace'];

/** White pages laid out like the PDF and shaped to the screen. They are turned, or join into one long sheet that scrolls by itself. Page-turner pedals send the same keys as a keyboard. */
export function Stage({ songs, start = 0, fullScreen = false, onSong, onClose }: Props) {
  const [at, setAt] = useState({ song: Math.min(start, Math.max(0, songs.length - 1)), page: 0 });
  /** Set while the sheet scrolls by itself: the block it started from. */
  const [scroll, setScroll] = useState<{ from: number } | null>(null);
  const [paused, setPaused] = useState(false);
  const sheet = useRef<HTMLDivElement>(null);
  const [paper, { width, height }] = useSize<HTMLDivElement>();
  const song = songs[Math.min(at.song, songs.length - 1)];
  useScreenAwake();
  useFullScreen(fullScreen);

  const margin = width < 600 ? 20 : 40;
  const perPage = width > height && width >= 700 ? 2 : 1;
  const column = (width - 2 * margin - (perPage - 1) * 48) / perPage;
  const top = Math.min(margin, 28);
  const long = Math.min(width - 2 * margin, SHEET);
  const blocksFor = (across: number) => {
    const size = Math.min(30, Math.max(23, across * 0.036));
    const room = repeatRoom(song?.lines ?? []);
    return song ? [<Heading key="title" song={song} />, ...song.lines.map((line) => <Block key={line.id} line={line} size={size} room={room} />)] : [];
  };
  const blocks = blocksFor(column);

  const [measure, heights] = useHeights([song, column]);
  const columns = paginate(heights, height - 2 * top);
  const pages = Math.ceil(columns.length / perPage);
  const page = Math.min(at.page, pages - 1);
  const next = songs[at.song + 1];
  const upNext = next && `Next: ${next.name}${next.key && ` in ${next.key}`}`;

  const startScroll = () => { setScroll({ from: columns[page * perPage]?.[0] ?? 0 }); setPaused(false); };
  const stopScroll = () => {
    const seen = [...sheet.current!.children].findIndex((block) => (block as HTMLElement).offsetTop + block.clientHeight > sheet.current!.parentElement!.scrollTop + top);
    const block = seen < 0 ? blocks.length - 1 : Math.min(seen, blocks.length - 1);
    setAt({ ...at, page: Math.floor(columns.findIndex((items) => items.includes(block)) / perPage) });
    setScroll(null);
  };
  useLayoutEffect(() => {
    if (!scroll) return;
    // The chart settles its own layout first; this still runs before anything is painted.
    const frame = requestAnimationFrame(() => {
      const first = sheet.current!.children[scroll.from] as HTMLElement | undefined;
      sheet.current!.parentElement!.scrollTop = scroll.from && first ? first.offsetTop - top : 0;
    });
    return () => cancelAnimationFrame(frame);
  }, [scroll, at.song]);

  const turn = (by: 1 | -1) => {
    if (scroll) {
      const view = sheet.current!.parentElement!;
      const last = sheet.current!.lastElementChild as HTMLElement;
      // Barely into a song, going back means the one before.
      const atEdge = by > 0 ? last.offsetTop + last.offsetHeight - view.clientHeight - view.scrollTop < 4 : view.scrollTop < view.clientHeight * 0.1;
      if (atEdge && songs[at.song + by]) { setAt({ song: at.song + by, page: 0 }); setScroll({ from: 0 }); setPaused(false); onSong?.(at.song + by); }
      else if (!atEdge || by < 0) view.scrollTop += by * view.clientHeight * 0.85;
    } else if (page + by >= 0 && page + by < pages) setAt({ ...at, page: page + by });
    else if (songs[at.song + by]) { setAt({ song: at.song + by, page: by > 0 ? 0 : Infinity }); onSong?.(at.song + by); }
  };

  const onKey = (e: KeyboardEvent) => {
    if (e.metaKey || e.ctrlKey || e.altKey || (scroll && (e.key === 'Escape' || e.key === ' '))) return;
    if (e.key === 'Escape') onClose();
    const by = FORWARD.includes(e.key) ? 1 : BACK.includes(e.key) ? -1 : 0;
    if (!by || ((e.key === ' ' || e.key === 'Enter') && (e.target as HTMLElement).closest('button'))) return;
    e.preventDefault();
    if (!e.repeat) turn(by);
  };
  const latestKey = useRef(onKey);
  useEffect(() => { latestKey.current = onKey; });
  useEffect(() => {
    const listen = (e: KeyboardEvent) => latestKey.current(e);
    addEventListener('keydown', listen);
    return () => removeEventListener('keydown', listen);
  }, []);

  const touch = useRef<{ x: number; y: number } | null>(null);
  const zoomed = () => (visualViewport?.scale ?? 1) > 1.05;

  return (
    <main className="stage">
      <div
        ref={paper} className="paper"
        onClick={(e) => { if (zoomed()) return; if (scroll) setPaused(!paused); else turn(e.clientX < innerWidth / 3 ? -1 : 1); }}
        onTouchStart={(e) => { touch.current = e.touches.length === 1 && !zoomed() ? { x: e.touches[0].clientX, y: e.touches[0].clientY } : null; }}
        onTouchEnd={(e) => {
          if (!touch.current) return;
          const [x, y] = [e.changedTouches[0].clientX - touch.current.x, e.changedTouches[0].clientY - touch.current.y];
          touch.current = null;
          if (Math.abs(x) > SWIPE && Math.abs(x) > Math.abs(y)) { e.preventDefault(); turn(x < 0 ? 1 : -1); }
        }}
      >
        <div ref={measure} className="measure" aria-hidden="true" style={{ width: column }}>{blocks}</div>
        {scroll ? (
          <div className="long">
            <div ref={sheet} style={{ width: long, padding: `${top}px 0 ${height * 0.6}px` }}>{blocksFor(long)}{next && <p className="up-next">{upNext}</p>}</div>
          </div>
        ) : <div className="spread" style={{ padding: `${top}px ${margin}px`, columnGap: 48, gridTemplateColumns: `repeat(${perPage}, ${column}px)` }}>
          {columns.slice(page * perPage, (page + 1) * perPage).map((items, c) => <div key={c}>{items.map((i) => blocks[i])}</div>)}
        </div>}
      </div>
      {scroll ? <footer><ScrollBar area={() => sheet.current!.parentElement!} paused={paused} onPause={setPaused} onStop={stopScroll} /></footer> : <footer>
        <IconButton name="close" label="Close" onClick={onClose} />
        <p aria-live="polite"><span>{song ? `Page ${page + 1} of ${pages}` : 'No songs'}</span>{next && <b>{upNext}</b>}</p>
        <IconButton name="left" label="Previous page" disabled={page === 0 && at.song === 0} onClick={() => turn(-1)} />
        <IconButton name="right" label="Next page" disabled={page >= pages - 1 && !next} onClick={() => turn(1)} />
        <button type="button" className={`primary small${songs.length > 1 ? ' brief' : ''}`} aria-label="Scroll" title="Scroll" disabled={!song} onClick={startScroll}><Icon name="down" /><span>Scroll</span></button>
      </footer>}
    </main>
  );
}

const Heading = ({ song }: { song: Song }) => <div className="title"><h1>{song.name}</h1>{details(song) && <p>{details(song)}</p>}</div>;

const Block = ({ line, size, room }: { line: Line; size: number; room: number }) => (
  <section className="line" style={{ fontSize: size * 0.72 }}>
    {line.section.trim() && <h2>{line.section}</h2>}
    {line.bars.length > 0 && <BarRows bars={line.bars} size={size} repeat={line.repeat} room={room} />}
    <Words line={line} />
  </section>
);

/** Heights of an element's children, measured before paint and again whenever they change. */
function useHeights(when: unknown[]) {
  const ref = useRef<HTMLDivElement>(null);
  const [heights, setHeights] = useState<number[]>([]);
  useLayoutEffect(() => {
    const measure = () => {
      const now = [...ref.current!.children].map((child) => child.getBoundingClientRect().height);
      setHeights((before) => (before.length === now.length && before.every((h, i) => h === now[i]) ? before : now));
    };
    measure();
    const watch = new ResizeObserver(measure);
    watch.observe(ref.current!);
    return () => watch.disconnect();
  }, when);
  return [ref, heights] as const;
}

/** Hides the browser around a performance. iPhones don't offer this, but an installed copy has nothing to hide. */
function useFullScreen(wanted: boolean) {
  useEffect(() => {
    if (!wanted) return;
    document.documentElement.requestFullscreen?.().catch(() => undefined);
    return () => { if (document.fullscreenElement) document.exitFullscreen().catch(() => undefined); };
  }, [wanted]);
}
