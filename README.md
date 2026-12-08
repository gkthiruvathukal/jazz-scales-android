# Jazz Scales for Android

[![Build](https://github.com/gkthiruvathukal/jazz-scales-android/actions/workflows/build.yml/badge.svg)](https://github.com/gkthiruvathukal/jazz-scales-android/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A native Android app for practicing jazz scales. Pick a key and a scale, see it in standard
notation, and hear it played back on a piano, guitar, bass or horn while the current note lights up.

It is the Android counterpart of the [Jazz Scales web app](https://jazz-scales.gkt.sh/), which
grew out of the [jazz-patterns](https://github.com/gkthiruvathukal/jazz-patterns) project: scale
charts and practice material generated with [Abjad](https://abjad.github.io/) and
[LilyPond](https://lilypond.org/). This app is built with Jetpack Compose and Material 3, not a
WebView wrapper, so it follows Android conventions and works without a network connection.

The app is free for anyone to use. It has no accounts, no ads, no analytics and no network access.

**▶ [Watch the demo](https://github.com/gkthiruvathukal/jazz-scales-android/releases/download/v0.2/jazz-scales-v0.2-demo.mp4)**
(v0.2, under 4 minutes, with sound; 7 MB, downloads to play).

> **Status: developer preview.** This is an early, unfinished version for testing. You use it at
> your own risk, and there is no guarantee of future support. The app asks you to acknowledge this
> the first time you open it. It has had a first try on a Pixel 8; most checking so far is in
> the emulator. See [TODO.md](TODO.md) for what is missing.

## What it does today

- **26 scales in 14 keys**, grouped by family in the scale menu, using the same data as the web app and the printed book, with the
  matching chord symbol (Cmaj7, Cm7b5, C7alt ...) shown at the top.
- **Notation** drawn on a Compose Canvas with the [Bravura](https://github.com/steinbergmedia/bravura)
  music font (SMuFL). One or two staff lines, accidentals shown as Auto, Sharps or Flats, and no
  notation library.
- **17 instruments** in four groups (Keys & Mallets, Guitar, Bass, Horns & Winds) with a sensible
  default register for each and an octave control from -3 to +3, all bundled so it works offline.
  There are two grand pianos, Grand Piano (Splendid) and Acoustic Grand Piano. A progress bar shows while an instrument is being decompressed.
  Sample-accurate timing keeps the tempo steady. Play, pause, resume, stop and loop.
- **Swing feels** after Ethan Iverson's "Take a Swing at It": Straight 1:1, 5-based 3:2, Triplet 2:1,
  Dotted 3:1, 7-based 4:3 and 9-based 5:4, with an off-beat accent and a down-beat level.
- **Interval patterns**: Steps, Seconds, Thirds through Sevenths, as looping two-measure phrases
  built from the scale's own tones.
- **Note highlight** that follows playback, plus a tempo from 40 to 240 BPM (default 96).
- **Developer-preview splash and acknowledgment**: a splash screen, then a first-launch screen where
  you accept the use-at-your-own-risk, no-guaranteed-support terms (asked once). An About dialog
  shows the version, the copyright, the credits, links, and ways to support the work with QR codes.
- **Your settings are remembered** between launches.
- **Material 3 with dynamic color**. The **Theme** button chooses System, Light or Dark.

## How it behaves

- **Loading a sound.** All sounds come with the app, so nothing is downloaded. Most are stored
  compressed and are unpacked when you pick them: a progress bar appears under the instrument picker
  and the Play button reads **Loading…** until the sound is ready. The app keeps the two most recently
  used sounds in memory, so switching between those is immediate and returning to an older one loads
  it again. Grand Piano (Splendid) is not compressed and is ready almost at once.
- **Changing things while it plays.** A new key, scale, interval pattern or instrument stops playback;
  press Play again. Tempo, loop, octave, swing feel, accent and down-beat level change as it plays.
- **Pause and Stop.** Pause keeps your place and Resume continues from it. Stop starts over.
- **Highlight.** The highlighted note is timed to the audio output, not to when the app prepares it.
- **Sound versus notation.** Octave changes only what you hear. Accidentals and staff lines change only
  what you see. Picking an instrument sets a suitable octave for it, which you can then adjust.
- **Very high notes.** Where an instrument has no recording that high, the nearest one is pitched up,
  so the note still sounds, though less naturally.
- **Theme.** **System** follows your phone's light or dark setting. Your choice is remembered.
- **Links.** Links in the About dialog open in your browser. The app itself has no network access.

## Screenshots

From the Pixel 8 emulator. Each step is explained in the [feature walkthrough](docs/screenshots/features.md).

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-splash.png" width="220" alt="Splash"><br><sub>Splash</sub></td>
    <td align="center"><img src="docs/screenshots/02-developer-preview.png" width="220" alt="Developer preview terms"><br><sub>Developer preview terms</sub></td>
    <td align="center"><img src="docs/screenshots/03-main.png" width="220" alt="C major, 96 BPM, Grand Piano"><br><sub>C major, 96 BPM, Grand Piano</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/04-key-menu.png" width="220" alt="Pick a key"><br><sub>Pick a key</sub></td>
    <td align="center"><img src="docs/screenshots/05-key-eb.png" width="220" alt="E♭ major"><br><sub>E♭ major</sub></td>
    <td align="center"><img src="docs/screenshots/06-scale-menu.png" width="220" alt="Pick a scale"><br><sub>Pick a scale</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/07-scale-dorian.png" width="220" alt="E♭ Dorian"><br><sub>E♭ Dorian</sub></td>
    <td align="center"><img src="docs/screenshots/08-scale-melodic-minor.png" width="220" alt="E♭ Melodic Minor"><br><sub>E♭ Melodic Minor</sub></td>
    <td align="center"><img src="docs/screenshots/09-tempo-slow.png" width="220" alt="Slow: 58 BPM"><br><sub>Slow: 58 BPM</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/10-tempo-fast.png" width="220" alt="Fast: 149 BPM"><br><sub>Fast: 149 BPM</sub></td>
    <td align="center"><img src="docs/screenshots/11-instrument-menu.png" width="220" alt="Pick an instrument"><br><sub>Pick an instrument</sub></td>
    <td align="center"><img src="docs/screenshots/12-instrument-vibraphone.png" width="220" alt="Vibraphone"><br><sub>Vibraphone</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/13-feel-menu.png" width="220" alt="Pick a swing feel"><br><sub>Pick a swing feel</sub></td>
    <td align="center"><img src="docs/screenshots/14-feel-swing-3-2.png" width="220" alt="3:2 swing"><br><sub>3:2 swing</sub></td>
    <td align="center"><img src="docs/screenshots/15-notation-sharps.png" width="220" alt="Sharps"><br><sub>Sharps</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/16-notation-one-staff-line.png" width="220" alt="One staff line"><br><sub>One staff line</sub></td>
    <td align="center"><img src="docs/screenshots/17-dark-theme.png" width="220" alt="Dark theme"><br><sub>Dark theme</sub></td>
    <td align="center"><img src="docs/screenshots/18-about.png" width="220" alt="About"><br><sub>About</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/19-theme-menu.png" width="220" alt="Choose a theme"><br><sub>Choose a theme</sub></td>
    <td align="center"><img src="docs/screenshots/20-loading.png" width="220" alt="Loading an instrument"><br><sub>Loading an instrument</sub></td>
    <td align="center"><img src="docs/screenshots/21-about-support.png" width="220" alt="Links and support"><br><sub>Links and support</sub></td>
  </tr>
</table>

## Install a preview build

Preview builds are published as GitHub pre-releases on the
[Releases page](https://github.com/gkthiruvathukal/jazz-scales-android/releases). Each release has
the app and its checksum, for example `jazz-scales-v0.2.apk` and `jazz-scales-v0.2.apk.sha256`.
Point releases (`v0.2`, `v0.3`) also have a demo video, `jazz-scales-v0.2-demo.mp4`.

You need an Android 8.0 (API 26) or newer phone. You do **not** need a computer, USB debugging or
developer mode:

1. On the phone, open the Releases page and download the `.apk`.
2. Open the downloaded file. When Android says it can't install apps from this source, choose
   **Settings** and turn on **Allow from this source** for the browser or Files app you used.
3. Go back and choose **Install**. Play Protect may warn about an unrecognised app, which is expected
   for a build outside the Play Store; choose **Install anyway**.
4. The first launch shows a splash screen and the developer-preview terms. Tick the box and choose
   **Continue** to use the app, or **Quit** to leave. The **About** button at the top shows the
   version, the copyright and the credits.

To check the download, compare `sha256sum jazz-scales-v0.2.apk` with the `.sha256` file. A new
release installs over the previous one. If an update is refused with a signature error, uninstall
the app first (this happens only if the signing key changed).

You can also install from a computer with `adb install -r jazz-scales-v0.2.apk`, or build it
yourself as described below.

## Build and run

You need JDK 17 and the Android SDK (platform 35, build-tools 35.0.0). Use the Gradle wrapper,
not a system Gradle: AGP 8.x does not work with Gradle 9.x.

**One-time setup.** On macOS (with [Homebrew](https://brew.sh)) or Debian/Ubuntu Linux:

```bash
tools/setup-env.sh
```

It installs JDK 17, the Android command-line tools, and the SDK packages (platform 35,
build-tools, platform-tools, emulator, an Android 15 system image), accepts the SDK licenses and
writes `local.properties`. It may ask for your password (`brew` or `sudo apt`). On Linux the
emulator also needs hardware virtualization (`/dev/kvm`). On other systems, install
[Android Studio](https://developer.android.com/studio) (it brings the JDK and SDK) or the pieces
listed above by hand.

```bash
./gradlew assembleDebug            # -> app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.gkt.jazzscales/.MainActivity
```

To build and try it in an emulator in one step, run:

```bash
tools/run-emulator.sh              # build, boot the emulator, install, launch
tools/run-emulator.sh --headless   # no emulator window (CI, remote machines)
```

The script finds the JDK and the Android SDK (from `JAVA_HOME`, `ANDROID_HOME`,
`local.properties` or the usual install locations), creates a Pixel 8 AVD (Android 15) if you
don't have one, reuses an emulator or phone that is already connected, and launches the app. Other
options: `--avd NAME`, `--no-build`, `--wipe`. It needs the SDK's `platform-tools`, `emulator` and
`cmdline-tools` packages.

The emulator and macOS setup notes are in [AGENTS.md](AGENTS.md). Every push and pull request is
built, linted and tested by [GitHub Actions](.github/workflows/build.yml), and the debug APK is
attached to each run as an artifact.

## Demo video

A script records a captioned portrait video of the app, with sound, from an Android emulator:

```bash
tools/make-demo-video.py                       # about 30 seconds -> build/demo/jazz-scales-demo.mp4
tools/make-demo-video.py --duration 180 --output ~/Desktop/jazz-scales.mp4   # every feature
tools/make-demo-video.py --duration 90 --list  # which scenes fit, without recording
```

`--duration` (15 to 600 seconds) sets how many scenes are included and how long each one plays. From
180 up, every feature is shown. Whatever is selected always plays a whole phrase, and menus take time,
so the result can run longer than asked (180 gives about 3½ minutes). It needs [scrcpy](https://github.com/Genymobile/scrcpy) 2.0 or newer,
ffmpeg and ImageMagick (`brew install scrcpy ffmpeg imagemagick`), plus the build setup above. It
builds the current source (or takes `--apk FILE`), starts a hidden emulator if none is running, and
fails if a playing scene has no sound. It uninstalls and reinstalls the app **on the emulator**, and
never touches a phone.

On GitHub, run **Actions → [Demo video](.github/workflows/demo-video.yml) → Run workflow**, enter a
duration, and download the video from the run's artifacts. Scenes and captions are listed near the top
of the script.

## Releasing

Releases are built by [a second workflow](.github/workflows/release.yml) that runs **only when a
version tag is pushed**. Pushes to `main` and pull requests run just the build and tests above.

```bash
git tag v0.2          # a point release; v0.2.1 would be a patch
git push origin v0.2
```

The workflow runs the unit tests, builds a signed release APK, checks the signature, and publishes a
GitHub **pre-release** containing `jazz-scales-v0.2.apk` and its `.sha256` checksum. For a point
release (`vX.Y`) it then records the demo video from that APK and attaches it, which takes about ten
more minutes; patch releases (`vX.Y.Z`) get no video. If only the video fails, the release stands: run
**Demo video** by hand with the tag to add it.

**The tag is the only place the version lives.** There is no version number to edit in the source:

- `versionName` is the tag without its `v` (`v0.2` gives `0.2`). Tags must look like `v0.2`, `v0.2.1`,
  or either with `-label`; anything else fails the workflow.
- `versionCode`, which Android uses to decide whether an APK is newer, is computed as
  major*10000 + minor*100 + patch (`v0.1.1` gives 101, `v0.2` gives 200, `v1.0` gives 10000), so
  keep minor and patch below 100.
- Local builds use `git describe`, so a debug build shows something like `0.1.0-3-gabc1234` between
  tags, and `0.0.0-dev` before the first tag.

**Signing.** The release APK is signed with a key stored as four repository secrets:
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and
`ANDROID_KEY_PASSWORD`. Keep a backup of the keystore outside the repository: without it, installed
copies can't be updated. Without the secrets, `./gradlew assembleRelease` produces an unsigned APK, so
local builds still work. Details for contributors are in [AGENTS.md](AGENTS.md).

## How it is put together

```mermaid
flowchart LR
    screen["<b>Screen</b><br>your choices"]
    data[("Scales and chords")]
    logic["<b>Music logic</b><br>builds the phrase"]
    sounds[("Instrument<br>samples")]
    player["<b>Player</b><br>you hear it"]
    notation["<b>Notation</b><br>you see it"]

    screen --> logic
    data --> logic
    logic --> notation
    logic --> player
    sounds --> player
    player -- "note now heard" --> notation
```

[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) has the detailed models: components and data flow, the
playback sequence, the transport states and the domain model.

| File | Role |
| --- | --- |
| `Scales.kt` | Data model, `scales.json` loader, and `sequenceForChart()`, a port of the web app's `sequence.ts` |
| `SamplePlayer.kt` | Sampler and sequencer on `AudioTrack`: swing, pause, note release |
| `Instruments.kt`, `SampleBank.kt` | The 17 instruments, and loading their samples |
| `Swing.kt` | Swing timing and velocity (plain Kotlin, unit-tested) |
| `NoteQueue.kt` | Holds each note's highlight until the note is heard |
| `ScaleGroups.kt` | Scale families for the scale menu |
| `ThemeMode.kt` | The System / Light / Dark choice |
| `Staff.kt` | Notation renderer on a Compose Canvas |
| `MainActivity.kt` | Material 3 UI |
| `Intro.kt` | Splash, developer-preview acknowledgment gate, About dialog |

`scales.json` is exported by the Python model in jazz-patterns and copied here unchanged. Music
logic is kept in plain Kotlin so it can be shared if an iOS version follows.

## Related projects

- **Web app:** https://jazz-scales.gkt.sh/ (installable PWA, works offline)
- **jazz-patterns:** https://github.com/gkthiruvathukal/jazz-patterns (the scales book, blues
  studies, and the web app source)

If you find the scales work useful, please cite it: Thiruvathukal, George K. "Jazz Scale Patterns
with Abjad and Lilypond". 2025. https://doi.org/10.6084/m9.figshare.29887028

## Acknowledgments

This work is inspired by Jamey Aebersold's Jazz Handbook, and by the teachers, mentors and
colleagues thanked in the
[jazz-patterns README](https://github.com/gkthiruvathukal/jazz-patterns#acknowledgments).

## License

Copyright © 2026 George K. Thiruvathukal. The code is released under the [MIT License](LICENSE).
Bundled third-party assets are listed in [NOTICE.md](NOTICE.md): the Bravura font (SIL Open Font
License 1.1), the Splendid Grand Piano samples (public domain), and the other instruments' samples,
from the FluidR3_GM soundfont (Creative Commons Attribution 3.0).