# AGENTS.md — Jazz Scales (Android)

Native Android rebuild of the web app in `../jazz-patterns/projects/web` (TypeScript + Vite PWA).
Goal: a good Material 3 Android app that follows platform guidelines, not a WebView wrapper.
The iOS version is a separate Swift project in `../jazz-scales-ios`, worked on in its own sessions; no
code is shared, so don't change it from here. If behavior changes here, tell the author it may need to
change there too.

## Resume here (state as of 2026-12-07)

**v0.2, a developer pre-release, is published**:
https://github.com/gkthiruvathukal/jazz-scales-android/releases/tag/v0.2 (signed APK, `.sha256` and a
3:48 demo video recorded by CI). Its app is the same as v0.1.1 apart from the version; what is new is
the demo video tooling, the point/patch release scheme and docs. The published v0.2 APK has run only in
CI's emulator (while recording).

The author has tried v0.1.0 on a Pixel 8 and noticed a delay on the non-piano instruments. The likely
cause is first-use decoding (not timed). The author chose **not** to cache decoded audio for now, as
long as users can see that loading is happening.

**Next up**
1. The author installs v0.2 on the Pixel 8. Fixes ship as `v0.2.1`; never reuse or move a published
   tag. A good first fix: the Play button has no accessibility label (see TODO.md). Also check whether
   playback continues after leaving the app.
2. By ear on the phone: note release (#1), octave extremes ±3 (#2, including the pitch-shifted high
   notes), highlight sync, the loading delay, and the new Acoustic Grand Piano.
3. Then [TODO.md](TODO.md): adaptive launcher icon (also the Android 12+ system splash), status-bar
   contrast, accessibility, tablet/landscape, the piano's other velocity layers, R8 release build.

**Working agreements**
- **No `Co-Authored-By` or any Claude attribution** in commits, PR bodies or files (the author
  dislikes it). Write plain commit messages.
- Make each fix its own clear commit; pushing requested work to `main` is fine. Ask before committing
  work that wasn't requested, and before tags, releases, issues or repo secrets.
- Say briefly what you are doing before longer steps, and bound every wait loop. Long silent commands
  read as being stuck.
- Verify UI work in the emulator (screenshots); say plainly what is verified and what isn't. Audio
  quality can't be judged on the emulator, only by ear on a phone.
- **Keep the models current.** `docs/ARCHITECTURE.md` (and the overview diagram in the README) describe
  the code as it is. Any change to files, data flow, threading, playback states or core types updates
  them in the same commit; its "Keeping this current" table says which diagram. Check before every
  commit that touches `app/src/main` or `tools/`. After editing a diagram, check on GitHub that it renders and
  reads clearly.
- Keep new controls out of a settings screen: on the main screen, in the top bar or a tab, or nothing.
  Don't tuck controls into the About dialog.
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
- An interrupted command may have partly run: check `git status` before going on.
- CI cancels an older run when a newer push arrives; "cancelled" there is not a failure.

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
./gradlew assembleDebug                      # -> app/build/outputs/apk/debug/app-debug.apk (~28 MB)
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

Demo video: `tools/make-demo-video.py` (README "Demo video"; `demo-video.yml` runs it by hand on
GitHub). It finds controls by their on-screen text, so renaming a control, scale or instrument means
updating its `storyboard()`. Things it relies on: reading the screen with `uiautomator` takes ~2 s and
far longer while notes play; the Play button has no text in the accessibility tree.

Checks CI runs (run them before pushing): `./gradlew assembleDebug lint testDebugUnitTest`.

## Layout

Models (components, playback sequence, transport states, domain) are in `docs/ARCHITECTURE.md`.

```
app/src/main/java/org/gkt/jazzscales/
  Scales.kt        data model, scales.json loader, sequenceForChart() — port of web sequence.ts
  SamplePlayer.kt  sampler + sequencer on AudioTrack (see below)
  Instruments.kt   instrument list (groups, default octaves, release), release and loudness math
  SampleBank.kt    loads the piano (raw PCM) and the other instruments (Ogg Vorbis, decoded with MediaCodec)
  Staff.kt         Compose Canvas notation renderer (see below)
  NoteQueue.kt     delays each highlight until its note is heard (plain Kotlin, unit-tested)
  ScaleGroups.kt   scale families for the grouped scale menu (mirrors SCALE_GROUPS in main.ts)
  ThemeMode.kt     System / Light / Dark choice
  Swing.kt         swing timing and velocity (plain Kotlin, unit-tested)
  Intro.kt         splash, first-launch developer-preview acknowledgment gate, About dialog
  MainActivity.kt  Material 3 UI (see Screen layout); wraps the app in IntroGate
app/src/main/res/drawable-nodpi/logo.png   splash/About logo (the web app's ii-V-I icon; placeholder)
app/src/main/res/drawable/qr_*.xml         QR codes for About, converted from the web app's SVGs
app/src/test/java/...  SwingTest, SequenceParityTest, InstrumentsTest, ScaleGroupsTest, NoteQueueTest; resources/sequence-fixtures.json
tools/             gen-sequence-fixtures.mjs, extract-gm-samples.mjs, setup-env.sh, run-emulator.sh, make-demo-video.py
.github/workflows/ build.yml (every push/PR), release.yml (tags only), demo-video.yml (point releases, or by hand)
app/src/main/assets/
  scales.json      copied verbatim from ../jazz-patterns/projects/web/src/data/scales.json
  Bravura.otf      SMuFL music font (SIL OFL)
  piano/<midi>.pcm raw 44.1 kHz mono s16le piano samples, MIDI 48–96 (28 files)
  instruments/<id>/<midi>.ogg  16 FluidR3_GM instruments, 25 Ogg files each (400 files, 8.1 MB)
```

## Screen layout

One screen that fits a phone without scrolling. The chord symbol is the top-bar title. Always visible:
Key and Scale, an Intervals slider (Steps to Sevenths), the staff, and Tempo with the Loop switch;
Play/Pause/Resume and Stop float bottom-right. Controls with sensible defaults live in three tabs, not
a settings screen: **Sound** (instrument picker with a loading progress bar, octave), **Feel** (swing preset, off-beat
accent, down-beat level) and **Notation** (Accidentals, Staff lines). Octave is playback-only
(`SamplePlayer.transpose`); the printed notes never change.
The top bar also has **Theme** (System / Light / Dark, saved as `theme` in SharedPreferences
`settings`; system bar icons follow it) and **About** (version, description, copyright, credits,
links, support QR codes). The Scale and Instrument menus have group headings (`GroupedDropdown`).
While an instrument loads, Play reads "Loading…" and ignores taps.
Each slider is a `SliderRow` with its label and value on the left so it takes one row. Keep new
controls out of a settings menu (see Working agreements).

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
- **Instruments**: 17 sounds in four groups, mirroring the web app (`Instruments.kt`). The default is the
  bundled Splendid Grand Piano (raw PCM; the web app labels the same set "Salamander"). The other 16,
  including the Acoustic Grand Piano, are FluidR3_GM samples (CC BY 3.0, credited in `NOTICE.md`)
  extracted by `tools/extract-gm-samples.mjs` as 25 unmodified Ogg Vorbis files each (every third semitone,
  A1 to A7, 8.1 MB in all). Picking an instrument applies its default octave (basses -2, trombone and tenor
  sax -1). Notes end at their duration with a short release so horns and basses stay articulate; both grand
  pianos ring out. Each instrument's loudness is matched to the Splendid piano's RMS (the FluidR3 samples
  are about 5-9x quieter) with a peak ceiling so boosting never clips. Some high recordings are digital
  silence and are skipped (`isSilent`). Ogg files are decoded on first use (`SamplePlayer.prepare`, with
  progress), and only the two most recent instruments stay in memory. If you change the instrument list,
  update the script, the list, and `InstrumentsTest`.
- **Preview gate** (`Intro.kt`): `IntroGate` shows a ~2.2 s splash (`SPLASH_MILLIS`, tap to skip), then
  the acknowledgment screen until the user ticks the box and continues; acceptance is stored in
  SharedPreferences `legal` (`accepted_terms` >= `TERMS_VERSION`; bump the constant to re-prompt
  everyone if the wording changes materially). Quit finishes the activity. An app can't gate its own
  install, so this gate is on first launch. The copyright line is `COPYRIGHT` ("© 2026 George K.
  Thiruvathukal"); keep it on the splash, the terms screen and About.
- **Audio** (`SamplePlayer.kt`): Splendid Grand Piano (same source as the web app's smplr
  `SplendidGrandPiano`), mezzo-piano layer, trimmed to 4 s with a 1 s fade. Other pitches are made by
  linear-interpolated resampling of the nearest sample. Note timing comes from the audio sample clock
  (render thread, 512-frame blocks), not timers, so tempo stays steady. `onNote` fires when each note reaches the
  output (`NoteQueue` against the `AudioTrack` timestamp), which drives the highlight.
- Samples were fetched from
  `https://smpldsnds.github.io/sfzinstruments-splendid-grand-piano/samples/Mp <Note>.ogg` and converted
  with ffmpeg (`-t 4 -af afade=t=out:st=3:d=1 -ac 1 -ar 44100 -f s16le`). Sharp-named files
  (e.g. `Mp G#2`) returned errors, so those pitches are resampled from neighbours.

## Releasing

`.github/workflows/release.yml` runs when a version tag is pushed. It takes the app version from the
tag, runs the unit tests, builds a signed release APK, verifies the signature with `apksigner`, and
publishes a GitHub **pre-release** with `jazz-scales-vTAG.apk` and its `.sha256`.

Two kinds of tag: **point releases** `vX.Y` (`v0.2`) and **patches** `vX.Y.Z` (`v0.2.1`). Only point
releases also get a demo video: a second job calls `demo-video.yml`, which records the released APK
(180 s) and attaches `jazz-scales-vX.Y-demo.mp4`. A failed video leaves the release in place; run
**Demo video** by hand with the tag to add it.

The tag is the single source of truth for the version: there is no `versionName` to edit.
`build.gradle.kts` derives `versionName` from the tag (the workflow passes it as `APP_VERSION`; local
builds use `git describe`, e.g. `0.2-3-gabc1234`, or `0.0.0-dev` with no tags) and `versionCode` as
major*10000 + minor*100 + patch (a point release is patch 0), so keep minor and patch under 100.

After a point release, once its video is attached, point the README's **Watch the demo** link (URL
and version) at the new one. Patches leave it alone.

To cut a release: commit and push to main, then `git tag v0.3 && git push origin v0.3`.

Signing uses four repository secrets: `ANDROID_KEYSTORE_BASE64` (the keystore, base64),
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Gradle reads them as the
env vars `JAZZ_KEYSTORE_FILE`, `JAZZ_KEYSTORE_PASSWORD`, `JAZZ_KEY_ALIAS`, `JAZZ_KEY_PASSWORD`; with
none set, `assembleRelease` produces an unsigned APK. Keep the keystore backed up outside the repo:
if it is lost, installed copies can't be updated (users would have to uninstall first).

## Status

Feature-complete for a first preview: notation (1 or 2 staff lines, Auto/Sharps/Flats), 17 instruments
with octave control, swing feels with accent and down-beat, pause/resume/stop/loop, saved settings,
interval patterns verified against the web app (2,548-case parity test), grouped scale menu, theme
choice, splash plus acknowledgment plus About, and a tag-driven signed release. Verified in the Pixel 8 emulator and by unit tests. On a
physical Pixel 8, only v0.1.0 has been tried so far.

Known gaps: placeholder launcher icon; status-bar clock contrast under edge-to-edge;
no accessibility pass; phone portrait only (tablet/landscape unchecked). Open issues: #1 (tune note
release times by ear) and #2 (octave extremes ±3). The prioritised list is [TODO.md](TODO.md). Reference
behavior for anything not yet ported lives in `../jazz-patterns/projects/web/README.md` and `src/`.

## License

MIT (see `LICENSE`). Bundled third-party assets (Bravura font under SIL OFL 1.1, public-domain piano
samples, FluidR3_GM samples under CC BY 3.0) are listed in `NOTICE.md`; keep `Bravura-OFL.txt` next to `Bravura.otf`.
