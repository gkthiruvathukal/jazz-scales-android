# Jazz Scales for Android

[![Build](https://github.com/gkthiruvathukal/jazz-scales-android/actions/workflows/build.yml/badge.svg)](https://github.com/gkthiruvathukal/jazz-scales-android/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A native Android app for practicing jazz scales. Pick a key and a scale, see it in standard
notation, and hear it played back on a piano while the current note lights up.

It is the Android counterpart of the [Jazz Scales web app](https://jazz-scales.gkt.sh/), which
grew out of the [jazz-patterns](https://github.com/gkthiruvathukal/jazz-patterns) project: scale
charts and practice material generated with [Abjad](https://abjad.github.io/) and
[LilyPond](https://lilypond.org/). This app is built with Jetpack Compose and Material 3, not a
WebView wrapper, so it follows Android conventions and works without a network connection.

The app is free for anyone to use. It has no accounts, no ads, no analytics and no network access.

> **Status: early MVP.** Notation, piano playback, looping and the note highlight work in the
> emulator. Many features of the web app are still to come; see [TODO.md](TODO.md).

## What it does today

- **26 scales in 14 keys**, using the same data as the web app and the printed book.
- **Notation** drawn on a Compose Canvas with the [Bravura](https://github.com/steinbergmedia/bravura)
  music font (SMuFL). It scales to any screen width and uses no notation library.
- **Piano playback** from bundled Splendid Grand Piano samples, with sample-accurate timing so
  the tempo stays steady.
- **Interval patterns**: Steps, Seconds, Thirds through Sevenths, as looping two-measure phrases
  built from the scale's own tones.
- **Note highlight** that follows playback, plus an adjustable tempo.
- **Material 3 with dynamic color**, following the system light or dark theme.

## Coming next

Pause and resume, swing feels, key signatures, sharps or flats preference, more instruments with
per-instrument octave, saved settings, an About screen, and a signed release build. The full list
is in [TODO.md](TODO.md).

## Build and run

You need JDK 17 and the Android SDK (platform 35, build-tools 35.0.0). Use the Gradle wrapper,
not a system Gradle: AGP 8.x does not work with Gradle 9.x.

```bash
./gradlew assembleDebug            # -> app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.gkt.jazzscales/.MainActivity
```

The emulator and macOS setup notes are in [AGENTS.md](AGENTS.md). Every push and pull request is
built, linted and tested by [GitHub Actions](.github/workflows/build.yml), and the debug APK is
attached to each run as an artifact.

## How it is put together

| File | Role |
| --- | --- |
| `Scales.kt` | Data model, `scales.json` loader, and `sequenceForChart()`, a port of the web app's `sequence.ts` |
| `PianoPlayer.kt` | Sampler and sequencer on `AudioTrack` |
| `Staff.kt` | Notation renderer on a Compose Canvas |
| `MainActivity.kt` | Material 3 UI |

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

The code is released under the [MIT License](LICENSE). Bundled third-party assets are listed in
[NOTICE.md](NOTICE.md): the Bravura font (SIL Open Font License 1.1) and the Splendid Grand Piano
samples (public domain).
