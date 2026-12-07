# AGENTS.md — Jazz Scales (Android)

Native Android rebuild of the web app in `../jazz-patterns/projects/web` (TypeScript + Vite PWA).
Goal: a good Material 3 Android app that follows platform guidelines, not a WebView wrapper.
iOS may follow later; keep music logic in plain Kotlin so it can be shared.

## Resume here (state as of 2026-11-29)

**v0.1.0, a developer pre-release, is published**:
https://github.com/gkthiruvathukal/jazz-scales-android/releases/tag/v0.1.0 (signed APK + `.sha256`).
`main` is at that commit, CI is green, and the working tree was clean after it.

**Next up** (the author deferred it earlier, and it settles open issues #1 and #2):
1. Install v0.1.0 on the author's Pixel 8 (steps in the README, no USB debugging needed) and listen.
   Check note release on horns/basses/vibraphone (#1), the octave extremes ±3 per instrument (#2),
   tempo steadiness, and whether the highlight matches what is heard.
2. Fix what the test finds and ship it as `v0.1.1`. Never reuse or move a published tag.
3. Then the rest of [TODO.md](TODO.md): the piano's other velocity layers, audible-time highlight
   sync, theme toggle, adaptive launcher icon (also the Android 12+ system splash), accessibility,
   tablet/landscape, R8 release build.

**Working agreements**
- **No `Co-Authored-By` or any Claude attribution** in commits, PR bodies or files (the author
  dislikes it). Write plain commit messages.
- Ask before committing or pushing work that wasn't requested, and before anything outward-facing
  (repo secrets, tags, releases, issues).
- Verify UI work in the emulator (screenshots); say plainly what is verified and what isn't. Audio
  quality can't be judged on the emulator, only by ear on a phone.
- Keep new controls out of a settings screen: tabs or nothing.
- Don't run `git stash` or other state-changing git commands "to look around".

**Credentials.** The release signing key lives only on the author's Mac, in
`~/.jazz-scales-signing/` (`release.jks`, `passwords.txt`; both mode 600, to be backed up by the
author), and as the four repository secrets listed under Releasing. Never commit them or print the
passwords. Losing the keystore means installed copies can't be updated.

**Two paths, one project**: `/Volumes/Work/jazz-scales-android` and `/Users/gthiruvathukal/Work/jazz-scales-android`.
Use the first. The Gradle/emulator environment variables below must be exported in every shell
(each tool call starts a fresh shell; the plain `./gradlew` fails with "Unable to locate a Java Runtime").

**Gotchas learned the hard way**
- macOS `sed -i` needs `''`; prefer small Python edits. Keep Kotlin raw strings (`"""`) out of Python
  triple-quoted strings.
- Lint is part of CI and `assembleRelease` and fails on errors, e.g. use `LocalActivity.current`, not
  `LocalContext.current as Activity`.
- The emulator needs a second or two to render after a tap; take screenshots after a short wait.
- aapt prints harmless `ResourceType` warnings for the placeholder launcher icon.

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

Scripts for a fresh checkout (both macOS and Linux):
- `tools/setup-env.sh` installs JDK 17, the Android command-line tools and the SDK packages (platform 35,
  build-tools 35.0.0, platform-tools, emulator, Android 15 system image), accepts licenses and writes
  `local.properties`. Homebrew on macOS, apt on Debian/Ubuntu. The macOS path is untested on a clean
  machine and the Linux path has never been run; fix it if a user reports a problem.
- `tools/run-emulator.sh [--avd NAME] [--headless] [--no-build] [--wipe]` finds the JDK and SDK without
  exported variables, builds, creates the `pixel8` AVD if missing, boots or reuses an emulator/device,
  installs and launches. Emulator log: `build/emulator.log`. Prefer it to hand-typed adb commands.

Physical phone: either enable Developer options → USB debugging, connect, and use the same
`adb install -r`, or sideload a release APK from the GitHub Releases page with no USB debugging (the
README's "Install a preview build"). A CI-built APK and a locally built one are signed with different
keys, so switching between them needs an uninstall first.

Checks CI runs (run them before pushing): `./gradlew assembleDebug lint testDebugUnitTest`.

## Layout

```
app/src/main/java/org/gkt/jazzscales/
  Scales.kt        data model, scales.json loader, sequenceForChart() — port of web sequence.ts
  SamplePlayer.kt  sampler + sequencer on AudioTrack (see below)
  Instruments.kt   instrument list (groups, default octaves, release), release and loudness math
  SampleBank.kt    loads the piano (raw PCM) and the other instruments (Ogg Vorbis, decoded with MediaCodec)
  Staff.kt         Compose Canvas notation renderer (see below)
  Swing.kt         swing timing and velocity (plain Kotlin, unit-tested)
  Intro.kt         splash, first-launch developer-preview acknowledgment gate, About dialog
  MainActivity.kt  Material 3 UI (see Screen layout); wraps the app in IntroGate
app/src/main/res/drawable-nodpi/logo.png   splash/About logo (the web app's ii-V-I icon; placeholder)
app/src/test/java/...  SwingTest, SequenceParityTest, InstrumentsTest; resources/sequence-fixtures.json
tools/             gen-sequence-fixtures.mjs, extract-gm-samples.mjs, setup-env.sh, run-emulator.sh
.github/workflows/ build.yml (every push/PR), release.yml (tags only)
app/src/main/assets/
  scales.json      copied verbatim from ../jazz-patterns/projects/web/src/data/scales.json
  Bravura.otf      SMuFL music font (SIL OFL)
  piano/<midi>.pcm raw 44.1 kHz mono s16le piano samples, MIDI 48–96 (28 files)
  instruments/<id>/<midi>.ogg  15 FluidR3_GM instruments, 25 Ogg files each (375 files, 7.6 MB)
```

## Screen layout

One screen that fits a phone without scrolling. The chord symbol is the top-bar title. Always visible:
Key and Scale, an Intervals slider (Steps to Sevenths), the staff, and Tempo with the Loop switch;
Play/Pause/Resume and Stop float bottom-right. Controls with sensible defaults live in three tabs, not
a settings screen: **Sound** (instrument picker, octave), **Feel** (swing preset, off-beat
accent, down-beat level) and **Notation** (Accidentals, Staff lines). Octave is playback-only
(`SamplePlayer.transpose`); the printed notes never change.
The top bar also has an **About** button (version, copyright, credits).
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
- **Preview gate** (`Intro.kt`): `IntroGate` shows a ~2.2 s splash (`SPLASH_MILLIS`, tap to skip), then
  the acknowledgment screen until the user ticks the box and continues; acceptance is stored in
  SharedPreferences `legal` (`accepted_terms` >= `TERMS_VERSION`; bump the constant to re-prompt
  everyone if the wording changes materially). Quit finishes the activity. An app can't gate its own
  install, so this gate is on first launch. The copyright line is `COPYRIGHT` ("© 2026 George K.
  Thiruvathukal"); keep it on the splash, the terms screen and About.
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

Feature-complete for a first preview: notation (1 or 2 staff lines, Auto/Sharps/Flats), 16 instruments
with octave control, swing feels with accent and down-beat, pause/resume/stop/loop, saved settings,
interval patterns verified against the web app (2,548-case parity test), splash plus acknowledgment
plus About, and a tag-driven signed release. Verified in the Pixel 8 emulator and by unit tests; the
author has not yet listened on a physical phone.

Known gaps: placeholder launcher icon; status-bar clock contrast under edge-to-edge; no theme toggle;
no accessibility pass; phone portrait only (tablet/landscape unchecked). Open issues: #1 (tune note
release times by ear) and #2 (octave extremes ±3). The prioritised list is [TODO.md](TODO.md). Reference
behavior for anything not yet ported lives in `../jazz-patterns/projects/web/README.md` and `src/`.

## License

MIT (see `LICENSE`). Bundled third-party assets (Bravura font under SIL OFL 1.1, public-domain piano
samples) are listed in `NOTICE.md`; keep `Bravura-OFL.txt` next to `Bravura.otf`.
