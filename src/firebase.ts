import { initializeApp } from 'firebase/app';
import { connectAuthEmulator, getAuth, GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signOut as leave } from 'firebase/auth';
import {
  collection, connectFirestoreEmulator, deleteDoc, doc, initializeFirestore, onSnapshot, persistentLocalCache, persistentMultipleTabManager, setDoc,
} from 'firebase/firestore';
import { songFromData, songToData, type Song } from './model/song';

/** The Android app's project. These values aren't secret; access is controlled by sign-in and the Firestore rules. */
const app = initializeApp({
  apiKey: 'AIzaSyAygmJuDJsO0KLmHbymJ5IEOjY3CEuCcEY',
  authDomain: 'chorder-6695e.firebaseapp.com',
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

/** Null when signed in or when the person backed out, otherwise what went wrong. */
export async function signIn(): Promise<string | null> {
  try {
    await signInWithPopup(auth, new GoogleAuthProvider().setCustomParameters({ prompt: 'select_account' }));
    return null;
  } catch (error: any) {
    if (['auth/popup-closed-by-user', 'auth/cancelled-popup-request', 'auth/user-cancelled'].includes(error.code)) return null;
    console.error(error);
    if (error.code === 'auth/popup-blocked') return 'Your browser blocked the Google window. Allow pop-ups for this site, then try again.';
    return 'Couldn’t sign in. Check your connection and try again.';
  }
}

export const signOut = () => leave(auth);

export interface SongList {
  songs: Song[];
  /** Some changes are only on this device so far. */
  waiting: boolean;
  /** Read from this device's copy; the server hasn't answered yet. */
  fromDevice: boolean;
}

const songsOf = (uid: string) => collection(db, 'users', uid, 'songs');

export const watchSongs = (uid: string, tell: (list: SongList) => void, failed: () => void) =>
  onSnapshot(songsOf(uid), { includeMetadataChanges: true }, (snapshot) => tell({
    songs: snapshot.docs.map((d) => songFromData(d.id, d.data())),
    waiting: snapshot.metadata.hasPendingWrites,
    fromDevice: snapshot.metadata.fromCache,
  }), (error) => { console.error(error); failed(); });

// These finish only once the server answers, so nothing waits for them: offline that could be hours.
export const saveSong = (uid: string, song: Song) => setDoc(doc(songsOf(uid), song.id), songToData(song), { merge: true });
export const deleteSong = (uid: string, id: string) => deleteDoc(doc(songsOf(uid), id));
