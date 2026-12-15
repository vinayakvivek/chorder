import { useState } from 'react';
import { BarRows } from './Chart';
import { signIn } from './firebase';
import { APK_URL, Icon } from './ui';

export function SignIn() {
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);
  const start = async () => {
    setBusy(true);
    setProblem(null);
    setProblem(await signIn());
    setBusy(false);
  };
  return (
    <main className="sign-in">
      <div className="motif" aria-hidden="true"><BarRows bars={[['C'], ['G'], ['Am'], ['F']]} size={innerWidth < 700 ? 40 : 64} selected={3} /></div>
      <h1>Chorder</h1>
      <p>Write chord sheets and read them while you play. Sign in to keep your songs backed up and on all your devices.</p>
      <div className="actions">
        <button type="button" className="primary" disabled={busy} onClick={start}>{busy ? 'Signing in…' : 'Sign in with Google'}</button>
        <a className="secondary" href={APK_URL}><Icon name="download" />Download for Android</a>
      </div>
      {problem && <p role="alert" className="problem">{problem}</p>}
    </main>
  );
}
