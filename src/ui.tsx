import { useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { installed } from './firebase';
import { parseChord, ROOTS } from './model/chord';

export const APK_URL = 'https://github.com/vinayakvivek/chorder/releases/latest/download/chorder.apk';

const PATHS = {
  add: 'M12 5v14M5 12h14',
  remove: 'M5 12h14',
  back: 'M19 12H5m7-7-7 7 7 7',
  check: 'm5 12.5 4.5 4.5L19 7.5',
  close: 'M6 6l12 12M18 6 6 18',
  down: 'M12 5v14m-7-7 7 7 7-7',
  download: 'M12 4v11m-5-5 5 5 5-5M5 20h14',
  edit: 'M4 20h4L19 9l-4-4L4 16zM13 7l4 4',
  erase: 'M9 5h11v14H9l-6-7zm3 4 5 6m0-6-5 6',
  grip: 'M5 9h14M5 15h14',
  left: 'm15 5-7 7 7 7',
  right: 'm9 5 7 7-7 7',
  page: 'M6 3h8l5 5v13H6zM14 3v5h5M9.5 13h6M9.5 17h6',
  more: 'M12 5.5v.01M12 12v.01M12 18.5v.01',
  search: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zm5-2 4.5 4.5',
  undo: 'M8 5 4 9l4 4M4 9h10a5 5 0 0 1 0 10h-4',
};

export const Icon = ({ name }: { name: keyof typeof PATHS }) => (
  <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth={name === 'more' ? 3.4 : 2.2} strokeLinecap="round" strokeLinejoin="round">
    <path d={PATHS[name]} />
  </svg>
);

export const IconButton = ({ name, label, className = '', ...rest }: { name: keyof typeof PATHS; label: string } & React.ComponentProps<'button'>) => (
  <button type="button" className={`icon ${className}`} aria-label={label} title={label} {...rest}><Icon name={name} /></button>
);

/** A panel over the page: rises from the bottom on phones, centred on larger screens. Esc or a click outside closes it. */
export function Sheet({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  const heading = useId();
  useEffect(() => {
    const dialog = ref.current!;
    if (!dialog.open) dialog.showModal();
    return () => dialog.close();
  }, []);
  return (
    <dialog ref={ref} aria-labelledby={heading} onCancel={(e) => { e.preventDefault(); onClose(); }} onPointerDown={(e) => { if (e.target === ref.current) onClose(); }}>
      <div className="sheet">
        <h2 id={heading}>{title}</h2>
        {children}
      </div>
    </dialog>
  );
}

export const MenuItem = ({ children, detail, danger, onClick }: { children: ReactNode; detail?: string; danger?: boolean; onClick: () => void }) => (
  <button type="button" className={`menu-item${danger ? ' danger' : ''}`} onClick={onClick}>{children}{detail && <small>{detail}</small>}</button>
);

/** All twelve notes. */
export const Roots = ({ chosen, onPick }: { chosen?: string; onPick: (root: string) => void }) => (
  <div className="grid six">
    {ROOTS.map((root) => <button type="button" key={root} className="key soft" aria-pressed={chosen === root} onClick={() => onPick(root)}>{root}</button>)}
  </div>
);

export function KeyPicker({ value, onChange }: { value: string; onChange: (key: string) => void }) {
  const current = parseChord(value);
  const minor = current?.quality === 'm';
  return (
    <fieldset>
      <legend>Key</legend>
      <Roots chosen={current?.root} onPick={(root) => onChange(current?.root === root ? '' : root + (minor ? 'm' : ''))} />
      {current && (
        <div className="grid two">
          <button type="button" className="key soft" aria-pressed={!minor} onClick={() => onChange(current.root)}>Major</button>
          <button type="button" className="key soft" aria-pressed={minor} onClick={() => onChange(`${current.root}m`)}>Minor</button>
        </div>
      )}
    </fieldset>
  );
}

export const TempoField = ({ value, onChange }: { value: string; onChange: (text: string) => void }) => (
  <label className="field">Tempo (optional)
    <input inputMode="numeric" placeholder="Beats per minute" value={value} onChange={(e) => onChange(e.target.value.replace(/\D/g, '').slice(0, 3))} />
  </label>
);

export const toTempo = (text: string) => Number(text) || null;

/** The size of an element, known before anything is painted and kept up to date. */
export function useSize<T extends HTMLElement>() {
  const ref = useRef<T>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  useLayoutEffect(() => {
    const measure = () => {
      const { clientWidth: width, clientHeight: height } = ref.current!;
      setSize((now) => (now.width === width && now.height === height ? now : { width, height }));
    };
    measure();
    const watch = new ResizeObserver(measure);
    watch.observe(ref.current!);
    return () => watch.disconnect();
  }, []);
  return [ref, size] as const;
}

/** Keeps the screen on while a song is open, where the browser allows it. */
export function useScreenAwake() {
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

/** iPads call themselves Macs, but Macs have no touch screen. */
export const onAppleTouch = /iPhone|iPad|Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1;
export const canAddToHomeScreen = onAppleTouch && !installed;
