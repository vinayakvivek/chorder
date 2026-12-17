import { useEffect, useState } from 'react';
import { IconButton } from './ui';

const SPEED = 'chorder.speed';

interface Props {
  /** The element whose content moves. */
  area: () => Element;
  paused: boolean;
  onPause: (paused: boolean) => void;
  onStop: () => void;
}

/** Auto-scroll and its controls. */
export function ScrollBar({ area, paused, onPause, onStop }: Props) {
  const [speed, setSpeed] = useState(() => Number(localStorage.getItem(SPEED)) || 3);
  const change = (by: number) => {
    const next = Math.min(9, Math.max(1, speed + by));
    setSpeed(next);
    localStorage.setItem(SPEED, String(next));
  };

  useEffect(() => {
    if (paused) return;
    const moving = area();
    let frame = 0;
    let last = performance.now();
    let place = moving.scrollTop;
    let held = false;
    const hold = (e: TouchEvent) => { held = e.touches.length > 0; };
    const tick = (now: number) => {
      // Scrolling by hand wins: wait for the finger, then carry on from wherever the page was left.
      if (held || Math.abs(moving.scrollTop - place) > 2) place = moving.scrollTop;
      if (!held) {
        place += (speed * 4 * (now - last)) / 1000;
        moving.scrollTop = place;
      }
      last = now;
      if (!held && place >= moving.scrollHeight - moving.clientHeight) onPause(true);
      else frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    const touches = ['touchstart', 'touchend', 'touchcancel'] as const;
    touches.forEach((type) => addEventListener(type, hold, { passive: true }));
    return () => { cancelAnimationFrame(frame); touches.forEach((type) => removeEventListener(type, hold)); };
  }, [speed, paused]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onStop();
      if (e.key === ' ' && !(e.target as HTMLElement).closest('button')) { e.preventDefault(); onPause(!paused); }
    };
    addEventListener('keydown', onKey);
    return () => removeEventListener('keydown', onKey);
  });

  return (
    <div className="scroll-bar">
      <IconButton name="remove" label="Scroll slower" onClick={() => change(-1)} />
      <b>Speed {speed}</b>
      <IconButton name="add" label="Scroll faster" onClick={() => change(1)} />
      <button type="button" className="text" onClick={() => onPause(!paused)}>{paused ? 'Resume' : 'Pause'}</button>
      <button type="button" className="primary small" onClick={onStop}>Stop</button>
    </div>
  );
}
