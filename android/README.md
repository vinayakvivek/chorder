# Chorder for Android

Write chord sheets and read them while you play. Kotlin and Jetpack Compose.

## Decisions

- **Storage: Firestore** (`users/{uid}/songs`), not Google Drive. It works offline and there is no sync code to maintain.
- **Its own Firebase project, `chorder-6695e`.** The website still uses `chorder-cf7cc`, so the two don't share songs.
- **Same song format as the website**, plus `section` on each line, so the site can move to this project later. The website rewrites the whole song when it saves, so it would need to learn about `section` first.
- **Reading never changes a song.** The key buttons only affect the screen; "Save in key of ..." in the song menu keeps the change.
- **The editor saves by itself** 0.8 s after the last change, on Done, and when the app goes to the background. The last save wins.
- **Four bars to a row**, or two or one when a bar's chords need more room.
- **Left out on purpose:** tuner, metronome, chord diagrams, setlists, collaboration.

## Layout

- `model/` chords, songs and the editor's rules. Plain Kotlin, no Android.
- `data/` Firestore and Google sign-in, behind interfaces the tests replace.
- `ui/` the screens. `share/` text and PDF.

## Build

Needs JDK 17 and the Android SDK (platform 35), with `sdk.dir` in `local.properties`.

    ./gradlew testDebugUnitTest   # screen pictures land in app/build/screens
    ./gradlew installDebug

Google sign-in only works for builds whose package name (`com.vinayak.chorder`) and signing SHA-1 are registered
as an Android app in the Firebase project. Another computer's debug key needs adding there too.

The font is Atkinson Hyperlegible Next, under the licence in `ATKINSON-OFL.txt`.
