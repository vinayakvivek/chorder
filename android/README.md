# Chorder for Android

Write chord sheets and read them while you play. Kotlin and Jetpack Compose.

## Decisions

- **Storage: Firestore** (`users/{uid}/songs`), not Google Drive. It works offline and there is no sync code to maintain.
- **Shared with the website.** Both use the Firebase project `chorder-6695e` and the same song format, and follow the same editing rules, so change `model/` here and `src/model/` together.
- **Reading never changes a song.** The key buttons only affect the screen; "Save in key of ..." in the song menu keeps the change.
- **The editor saves by itself** 0.8 s after the last change, on Done, and when the app goes to the background. The last save wins.
- **Four bars to a row**, or two or one when a bar's chords need more room.
- **Pages fill the screen** instead of copying A4, so chords stay readable on a phone. Wide screens get two columns. While scrolling they join
  into one long page, one column wide.
- **Repeats hang after the last bar.** If any line repeats, every line leaves the same room for it, so bars stay lined up.
- **A set list points at songs** and adds only an order and a key, so editing a song updates every set it's in.
- **Left out on purpose:** tuner, metronome, chord diagrams, collaboration.

## Layout

- `model/` chords, songs and the editor's rules. Plain Kotlin, no Android.
- `data/` Firestore and Google sign-in, behind interfaces the tests replace.
- `ui/` the screens. `share/` text and PDF.

## Build

Needs JDK 17 and the Android SDK (platform 35), with `sdk.dir` in `local.properties`.

    ./gradlew testDebugUnitTest   # screen pictures land in app/build/screens
    ./gradlew installDebug
    ./gradlew assembleRelease     # the APK the website links to

Google sign-in only works for builds whose package name (`com.vinayak.chorder`) and signing SHA-1 are registered
as an Android app in the Firebase project. Another computer's debug key needs adding there too.

Releases are signed with the debug key in `~/.android/debug.keystore`. Keep a backup: without it, a new version can't
install over an old one. To publish a version, raise `versionCode` and `versionName`, build, and attach the APK to a new
GitHub release as `chorder.apk`, tagged `android-v` plus the `versionName` (say `android-v1.3`); the website always links
to the latest. Copies from 1.2 on check that release when they start and offer the update on the song list; Android
still asks the person to confirm the install (`data/Updates.kt`).

The font is Atkinson Hyperlegible Next, under the licence in `ATKINSON-OFL.txt`.
