import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { parseChord, ROOTS } from './model/chord';

export const APK_URL = 'https://github.com/vinayakvivek/chorder/releases/latest/download/chorder.apk';

const PATHS = {
  add: 'M12 5v14M5 12h14',
  remove: 'M5 12h14',
  back: 'M19 12H5m7-7-7 7 7 7',
  close: 'M6 6l12 12M18 6 6 18',
  down: 'M12 5v14m-7-7 7 7 7-7',
  download: 'M12 4v11m-5-5 5 5 5-5M5 20h14',
  edit: 'M4 20h4L19 9l-4-4L4 16zM13 7l4 4',
  erase: 'M9 5h11v14H9l-6-7zm3 4 5 6m0-6-5 6',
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

export function KeyPicker({ value, onChange }: { value: string; onChange: (key: string) => void }) {
  const current = parseChord(value);
  const minor = current?.quality === 'm';
  return (
    <fieldset>
      <legend>Key</legend>
      <div className="grid six">
        {ROOTS.map((root) => {
          const on = current?.root === root;
          return <button type="button" key={root} className="key soft" aria-pressed={on} onClick={() => onChange(on ? '' : root + (minor ? 'm' : ''))}>{root}</button>;
        })}
      </div>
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

/** The width of an element, kept up to date. */
export function useWidth<T extends HTMLElement>() {
  const ref = useRef<T>(null);
  const [width, setWidth] = useState(0);
  useEffect(() => {
    const watch = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width));
    watch.observe(ref.current!);
    return () => watch.disconnect();
  }, []);
  return [ref, width] as const;
}
