# Chorder

Write chord sheets and read them while you play. On the web and on [Android](android/README.md), with the same songs on both.

## Website

React and TypeScript, built with Vite. It runs at https://chorder-6695e.firebaseapp.com (the `.web.app` address forwards there). Songs and set lists are kept in Firebase (project `chorder-6695e`), under `users/{uid}/songs` and `users/{uid}/setlists`; `firestore.rules` keeps them private to each account.

    npm install
    npm start        # http://localhost:5173
    npm test
    npm run build && npx firebase-tools deploy

- `src/model/` holds chords, songs and the editor's rules, with no browser code. The Android app has the same rules in Kotlin.
- `src/styles.css` holds the colours and type, matching the app's `Theme.kt`.
- `src/sw.js` keeps the site on the device, so it opens offline and can be added to an iPad's Home Screen.
- The download link points at `chorder.apk` in the latest GitHub release. Firebase's free hosting doesn't accept APK files.

`npm start` uses your real songs. To use local Firebase emulators instead, run `VITE_EMULATORS=1 npm start`.

The earlier version of the site is still at https://chorder-cf7cc.web.app, with its own separate songs.
