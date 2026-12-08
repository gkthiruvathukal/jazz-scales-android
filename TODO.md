# TODO — remaining work to rebuild the web app on Android

Reference behavior: `../jazz-patterns/projects/web` (README feature list, `src/`).
Done so far is described in [AGENTS.md](AGENTS.md). Items are in suggested order.

## 1. Transport and feel
- [x] Pause / resume in place (80 ms fade, schedule held; Stop resets)
- [x] Loop toggle in the UI
- [x] Swing presets: Straight 1:1, 5-based 3:2, Triplet 2:1, Dotted 3:1, 7-based 4:3, 9-based 5:4 (timing measured on the emulator and unit-tested)
- [x] Off-beat accent and down-beat level (active for swung feels)
- [x] Note highlight stays in sync through pause/resume and loop
- [x] Audible-time highlight sync: highlights follow the AudioTrack timestamp (still to confirm by ear on a phone)
- [x] Tempo range and default match the web app: 40–240, default 96

## 2. Notation
- [x] ~~Key signatures~~ Decided against: the web app and print book write an accidental on every sharp/flat note, and most of the 26 scales are not diatonic
- [x] Accidentals preference: auto / sharps / flats (saved with the other settings)
- [x] ~~Short scales padded with rests~~ Not needed: every pattern yields exactly 16 notes, so the web app's rest padding never triggers
- [ ] Accidental collision handling (beams dropped on purpose: eighths use individual stems and flags)
- [x] Larger staff on phones (2-line layout, now the default)
- [ ] Check wide and tablet layouts
- [x] Step/degree labels: verified against the web app for every pattern (parity test)

## 3. Settings and app chrome
- [x] Persist last key, scale, pattern, tempo and loop (SharedPreferences; move to DataStore if settings grow)
- [x] Scale picker grouped by family, as in the web app (`ScaleGroups.kt`)
- [x] In-app dark / light / system theme toggle (Theme button in the top bar)
- [x] Version shown in the app (About dialog), with a link to releases
- [x] About dialog with copyright, credits, project description, free-for-all statement, links and QR codes
- [ ] Status-bar icon contrast under edge-to-edge

## 4. Instruments (largest item)
- [x] Decide the audio engine: pre-rendered samples (FluidR3_GM, CC BY 3.0) over SF2 + synth; kept native-code free
- [x] General MIDI instruments grouped as Keys & Mallets, Guitar, Bass, Horns & Winds (16 + the Splendid piano)
- [x] Instrument picker UI (Sound tab)
- [x] Progress bar and "Loading…" on Play while an instrument loads
- [ ] Review the delay on non-piano instruments (noticed on a Pixel 8); likely first-use decoding, not yet timed
- [x] Silent high samples are skipped, so those notes are pitch-shifted from the nearest real one (how they sound is part of #2)
- [x] Two pianos, as in the web app: GM Acoustic Grand Piano and Grand Piano (Splendid, which the web app labels "Salamander")
- [x] Per-instrument default octave (e.g. basses −2, low horns −1)
- [x] Octave control, −3 to +3, playback only (Sound tab)
- [ ] Piano: all four velocity layers, and the sharp-named samples that failed to download
- [x] Keep the APK size reasonable (debug APK is now ~28 MB)

## 5. Interval patterns
- [x] Verify Seconds … Sevenths sequences note-for-note against the web app
- [x] Unit tests: Kotlin `sequenceForChart` vs output from `sequence.ts` for all 26 scales × 14 keys × 7 patterns (`SequenceParityTest`; 2,548 cases)

## 6. Platform quality
- [ ] Adaptive launcher icon (currently a placeholder)
- [ ] Accessibility: content descriptions or a text alternative for the staff; TalkBack pass
- [ ] Accessibility bug: the Play/Pause/Resume/Loading button exposes no text to accessibility services
- [ ] Tablet and landscape layouts
- [ ] Audio focus handling; optional background playback with a media notification
- [ ] Full listening test of v0.2 on a physical Pixel 8 (v0.1.0 had a first try), including audio latency; settles issues #1 and #2

## 7. Release
- [x] Tag-triggered release workflow with a signed APK and tag-derived versions
- [x] Signing keystore generated (`~/.jazz-scales-signing/`, back it up), secrets set, v0.1.0, v0.1.1 and v0.2 published
- [ ] R8-minified release build
- [ ] Demo video that plays in the browser and updates itself: a GitHub Pages page published by the release workflow (the author expects to do this later)
- [ ] Optionally publish the demo on YouTube and link it from the README (credit: FluidR3_GM by Frank Wen, CC BY 3.0)
- [ ] Play Store listing: icon, screenshots, privacy statement (the app has no accounts and no network)
- [x] CI build (GitHub Actions): build.yml on every push/PR, release.yml on tags

## Not needed
- Offline sound manager and PWA install flow: sounds are bundled in the APK.
  Revisit only if instrument samples grow too large to bundle.

## Later
- [x] iOS: decided on a separate Swift/SwiftUI project (`../jazz-scales-ios`); its work is tracked there
- [ ] Other jazz-patterns subprojects, such as the blues studies
