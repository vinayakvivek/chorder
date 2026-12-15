import { initializeApp } from 'firebase/app';
import { connectAuthEmulator, getAuth, getRedirectResult, GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signInWithRedirect, signOut as leave } from 'firebase/auth';
import {
  collection, connectFirestoreEmulator, deleteDoc, doc, initializeFirestore, onSnapshot, persistentLocalCache, persistentMultipleTabManager, setDoc,
} from 'firebase/firestore';
import { setFromData, setToData, type SetList } from './model/setlist';
import { songFromData, songToData, type Song } from './model/song';

/** The site runs here so that signing in stays on one address, which installed copies on iPads need. */
export const HOME = 'chorder-6695e.firebaseapp.com';

/** The Android app's project. These values aren't secret; access is controlled by sign-in and the Firestore rules. */
const app = initializeApp({
  apiKey: 'AIzaSyAygmJuDJsO0KLmHbymJ5IEOjY3CEuCcEY',
  authDomain: HOME,
  projectId: 'chorder-6695e',
});
const auth = getAuth(app);
const db = initializeFirestore(app, { localCache: persistentLocalCache({ tabManager: persistentMultipleTabManager() }) });

if (import.meta.env.VITE_EMULATORS) {
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true });
  connectFirestoreEmulator(db, '127.0.0.1', 8080);
}

export interface User { uid: string; name: string; email: string }

export const onUser = (tell: (user: User | null) => void) =>
  onAuthStateChanged(auth, (u) => tell(u && { uid: u.uid, name: u.displayName ?? '', email: u.email ?? '' }));

/** Opened from a Home Screen icon rather than in a browser tab. */
export const installed = matchMedia('(display-mode: standalone)').matches || (navigator as { standalone?: boolean }).standalone === true;

/** Null when signed in or when the person backed out, otherwise what went wrong. */
export async function signIn(): Promise<string | null> {
  const google = new GoogleAuthProvider().setCustomParameters({ prompt: 'select_account' });
  // Installed apps can't rely on pop-ups, so Google's page takes over the window and comes back.
  if (installed && location.hostname === HOME) return problemWith(signInWithRedirect(auth, google));
  return problemWith(signInWithPopup(auth, google));
}

export const signInProblem = () => problemWith(getRedirectResult(auth));

async function problemWith(attempt: Promise<unknown>): Promise<string | null> {
  try {
    await attempt;
    return null;
  } catch (error: any) {
    if (['auth/popup-closed-by-user', 'auth/cancelled-popup-request', 'auth/user-cancelled'].includes(error.code)) return null;
    console.error(error);
    if (error.code === 'auth/popup-blocked') return 'Your browser blocked the Google window. Allow pop-ups for this site, then try again.';
    return 'Couldn’t sign in. Check your connection and try again.';
  }
}

export const signOut = () => leave(auth);

export interface Watched<T> {
  items: T[];
  /** Some changes are only on this device so far. */
  waiting: boolean;
  /** Read from this device's copy; the server hasn't answered yet. */
  fromDevice: boolean;
}

// Saving and deleting finish only once the server answers, so nothing waits for them: offline that could be hours.
function store<T extends { id: string }>(name: string, read: (id: string, data: any) => T, write: (item: T) => object) {
  const all = (uid: string) => collection(db, 'users', uid, name);
  return {
    watch: (uid: string, tell: (now: Watched<T>) => void, failed: () => void) =>
      onSnapshot(all(uid), { includeMetadataChanges: true }, (snapshot) => tell({
        items: snapshot.docs.map((d) => read(d.id, d.data())),
        waiting: snapshot.metadata.hasPendingWrites,
        fromDevice: snapshot.metadata.fromCache,
      }), (error) => { console.error(error); failed(); }),
    save: (uid: string, item: T) => setDoc(doc(all(uid), item.id), write(item), { merge: true }),
    remove: (uid: string, id: string) => deleteDoc(doc(all(uid), id)),
  };
}

export const songStore = store<Song>('songs', songFromData, songToData);
export const setStore = store<SetList>('setlists', setFromData, setToData);
