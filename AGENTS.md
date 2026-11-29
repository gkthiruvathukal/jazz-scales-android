# AGENTS.md — Jazz Scales (Android)

Native Android rebuild of the web app in `../jazz-patterns/projects/web` (TypeScript + Vite PWA).
Goal: a good Material 3 Android app that follows platform guidelines, not a WebView wrapper.
iOS may follow later; keep music logic in plain Kotlin so it can be shared.

## Stack

- Kotlin 2.2, Jetpack Compose (BOM 2025.06.01), Material 3 with dynamic color.
- AGP 8.11.1, **Gradle 8.14.3 via the wrapper** (`./gradlew`). Do not use Homebrew's `gradle` (9.x) to build:
  AGP 8.x is incompatible with Gradle ≥ 9.6.
- `minSdk 26`, `compileSdk/targetSdk 35`. Package `org.gkt.jazzscales`.
- No NDK, no third-party audio or notation libraries.

## Environment (macOS, Apple Silicon)

Installed with Homebrew: `openjdk@17`, `gradle` (only used to generate the wrapper), `ffmpeg`,
cask `android-commandlinetools`. SDK root: `/opt/homebrew/share/android-commandlinetools`
(also in `local.properties`, which is git-ignored). Installed SDK packages: platform-tools,
`platforms;android-35`, `build-tools;35.0.0`, `emulator`, `system-images;android-35;google_apis;arm64-v8a`.

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export PATH=$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
```

## Build, run, sideload

```bash
./gradlew assembleDebug                      # -> app/build/outputs/apk/debug/app-debug.apk (~20 MB)
emulator -avd pixel8 &                       # Pixel 8 AVD, Android 15
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.gkt.jazzscales/.MainActivity
adb exec-out screencap -p > shot.png         # screenshot for visual checks
```

Physical phone: enable Developer options → USB debugging, connect, then the same `adb install -r`.

## Layout

```
app/src/main/java/org/gkt/jazzscales/
  Scales.kt        data model, scales.json loader, sequenceForChart() — port of web sequence.ts
  SamplePlayer.kt  sampler + sequencer on AudioTrack (see below)
  Instruments.kt   instrument list (groups, default octaves, release), release and loudness math
  SampleBank.kt    loads the piano (raw PCM) and the other instruments (Ogg Vorbis, decoded with MediaCodec)
  Staff.kt         Compose Canvas notation renderer (see below)
  Swing.kt        swing timing and velocity (plain Kotlin, unit-tested)
  MainActivity.kt  Material 3 UI (see Screen layout)
app/src/main/assets/
  scales.json      copied verbatim from ../jazz-patterns/projects/web/src/data/scales.json
  Bravura.otf      SMuFL music font (SIL OFL)
  piano/<midi>.pcm raw 44.1 kHz mono s16le piano samples, MIDI 48–96 (28 files)
```

## Screen layout

One screen that fits a phone without scrolling. The chord symbol is the top-bar title. Always visible:
Key and Scale, an Intervals slider (Steps to Sevenths), the staff, and Tempo with the Loop switch;
Play/Pause/Resume and Stop float bottom-right. Controls with sensible defaults live in two tabs, not
a settings screen: **Sound** (instrument picker, octave), **Feel** (swing preset, off-beat
accent, down-beat level) and **Notation** (Accidentals, Staff lines). Octave is playback-only
(`SamplePlayer.transpose`); the printed notes never change.
Each slider is a `SliderRow` with its label and value on the left so it takes one row. Keep new
controls out of a settings menu: put them in a tab or leave them out.

## Key design decisions

- **Data**: `scales.json` is the single source of truth, exported by the Python/Abjad model. Re-copy it
  when the web app's data changes; don't hand-edit. Notes carry spelling (`name`/`accidental`) plus
  `flat_*`/`sharp_*` alternates (not yet used here).
- **Sequence logic** (`sequenceForChart`) must stay behaviorally identical to `sequence.ts`: every
  pattern is a 16-eighth, two-measure phrase that loops cleanly. `SequenceParityTest` enforces this for
  all 2,548 scale × key × pattern combinations against `app/src/test/resources/sequence-fixtures.json`,
  which `node tools/gen-sequence-fixtures.mjs` generates from the web app's real `sequence.ts` (Node 22.18+;
  pass the web app path if it is not at `../jazz-patterns/projects/web`). When `scales.json` or
  `sequence.ts` changes, re-copy the data, regenerate, run `./gradlew testDebugUnitTest`, and commit the
  fixture. The test also fails if the fixture is older than the app's `scales.json`.
- **Accidentals**: every sharp/flat is written on its note and there is no key signature, matching the web app and print book. The Auto/Sharps/Flats preference swaps the displayed spelling only (`Note.spelled`); the data's alternates exist only for the ten black keys, so the octave never changes and playback uses `midi`.
- **Notation** (`Staff.kt`): no library. Draws lines/beams with Canvas and glyphs (clef, noteheads,
  accidentals, time sig) from Bravura via SMuFL code points. All geometry is in staff-space units, so it
  scales with width. Eighths are deliberately unbeamed: each note has its own stem and SMuFL flag, stem up below the middle line (B4 = step 34) and down on or above it, 3.5 spaces long (extended to reach the middle line). The canvas is cropped to the drawn extent (`staffExtent`), so keep it in sync with the drawing code. A setting picks 1 or 2 staff lines (default 2: one measure per line, 34 staff spaces wide so the notation is larger and accidentals have room; 1 line is two measures in 44 spaces and gets crowded with many accidentals). The clef repeats on each line; the time signature appears only on the first.
  Staff step numbering: C4 = 28, bottom line E4 = 30.
- **Swing** (`Swing.kt`, plain Kotlin, unit-tested): eighths play in beat pairs, down-beat first. The off-beat lands at `ratio/(ratio+1)` of the beat; the accent adds velocity to the off-beat and the down-beat level sets the other, both only when swung (as in `player.ts`). Velocity scales the single piano layer's gain. Settings are read per note, so they change live. Run `./gradlew testDebugUnitTest`.
- **Instruments**: 16 sounds in four groups, mirroring the web app (`Instruments.kt`). The piano is the
  bundled Splendid Grand Piano; the other 15 are FluidR3_GM samples (CC BY 3.0, credited in `NOTICE.md`)
  extracted by `tools/extract-gm-samples.mjs` as 25 unmodified Ogg Vorbis files each (every third semitone,
  A1 to A7, 7.6 MB in all). Picking an instrument applies its default octave (basses -2, trombone and tenor
  sax -1). Non-piano notes end at their duration with a short release so horns and basses stay articulate
  (the piano rings out as before). Each instrument's loudness is matched to the piano's RMS (the FluidR3
  samples are about 5-9x quieter) with a peak ceiling so boosting never clips. Only the two most recent
  instruments stay decoded in memory. If you change the instrument list, update the script, the list, and
  `InstrumentsTest`.
- **Audio** (`SamplePlayer.kt`): Splendid Grand Piano (same source as the web app's smplr
  `SplendidGrandPiano`), mezzo-piano layer, trimmed to 4 s with a 1 s fade. Other pitches are made by
  linear-interpolated resampling of the nearest sample. Note timing comes from the audio sample clock
  (render thread, 512-frame blocks), not timers, so tempo stays steady. `onNote` fires as each note is
  scheduled (≈ one buffer ahead of audible), which drives the highlight.
- Samples were fetched from
  `https://smpldsnds.github.io/sfzinstruments-splendid-grand-piano/samples/Mp <Note>.ogg` and converted
  with ffmpeg (`-t 4 -af afade=t=out:st=3:d=1 -ac 1 -ar 44100 -f s16le`). Sharp-named files
  (e.g. `Mp G#2`) returned errors, so those pitches are resampled from neighbours.

## Releasing

`.github/workflows/release.yml` runs when a tag `vX.Y.Z` is pushed. It takes the app version from the
tag, runs the unit tests, builds a signed release APK, verifies
the signature with `apksigner`, and publishes a GitHub **pre-release** with two files:
`jazz-scales-vX.Y.Z.apk` and `jazz-scales-vX.Y.Z.apk.sha256`.

The tag is the single source of truth for the version: there is no `versionName` to edit.
`build.gradle.kts` derives `versionName` from the tag (the workflow passes it as `APP_VERSION`; local
builds use `git describe`, e.g. `0.1.0-3-gabc1234`, or `0.0.0-dev` with no tags) and `versionCode`
as major*10000 + minor*100 + patch, so keep minor and patch under 100. Tags must look like `v0.1.0`
or `v0.1.0-label`.

To cut a release: commit and push to main, then `git tag v0.1.0 && git push origin v0.1.0`.

Signing uses four repository secrets: `ANDROID_KEYSTORE_BASE64` (the keystore, base64),
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Gradle reads them as the
env vars `JAZZ_KEYSTORE_FILE`, `JAZZ_KEYSTORE_PASSWORD`, `JAZZ_KEY_ALIAS`, `JAZZ_KEY_PASSWORD`; with
none set, `assembleRelease` produces an unsigned APK. Keep the keystore backed up outside the repo:
if it is lost, installed copies can't be updated (users would have to uninstall first).

## Status

Working MVP, verified in the Pixel 8 emulator: renders notation, plays and loops the piano, moves the
highlight. Audio quality has not been listened to by the author yet; not yet run on a physical device.

Known gaps in the MVP: straight eighths only; no key signature (accidentals written on every note);
no pause/resume; placeholder launcher icon; status-bar clock contrast; staff is small on phones.

## Remaining work to match the web app

See the roadmap in the project conversation/README; in short: transport (pause/resume), swing feel and
accents, instruments, octave shift, accidental preference, key signatures, offline sound management
(unneeded if samples stay bundled), dark/light toggle, About screen, icon, tablet layout, release
signing. Reference behavior lives in `../jazz-patterns/projects/web/README.md` and `src/`.

## License

MIT (see `LICENSE`). Bundled third-party assets (Bravura font under SIL OFL 1.1, public-domain piano
samples) are listed in `NOTICE.md`; keep `Bravura-OFL.txt` next to `Bravura.otf`.
