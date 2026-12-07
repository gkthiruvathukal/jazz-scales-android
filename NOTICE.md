# Third-party notices

The Jazz Scales source code is released under the MIT License (see [LICENSE](LICENSE)).
The bundled assets below are separate works with their own terms.

## Bravura music font — SIL Open Font License 1.1

`app/src/main/assets/Bravura.otf` is Bravura, copyright © Steinberg Media Technologies GmbH,
with Reserved Font Name "Bravura". It is used under the SIL Open Font License, Version 1.1.
The full license text is in `app/src/main/assets/Bravura-OFL.txt`. The font is bundled unmodified.
Source: https://github.com/steinbergmedia/bravura

## Splendid Grand Piano samples — public domain

`app/src/main/assets/piano/*.pcm` are derived from the Splendid Grand Piano sample set
(Steinway samples released into the public domain by AKAI in the early 2000s; SFZ mapping by kinwie),
trimmed, faded and converted to raw 44.1 kHz mono PCM. No permission is required; credited here as a courtesy.
Source: https://github.com/sfzinstruments/SplendidGrandPiano

## Instrument samples (all sounds except the Splendid piano) — CC BY 3.0

`app/src/main/assets/instruments/` holds samples of 16 General MIDI instruments (acoustic grand and electric piano,
vibraphone, marimba, nylon and jazz guitar, three basses, trumpet, muted trumpet, trombone, alto and
tenor sax, flute, clarinet). They come from the FluidR3_GM soundfont by Frank Wen, as pre-rendered by
the midi-js-soundfonts project (https://github.com/gleitz/midi-js-soundfonts), and are used under the
Creative Commons Attribution 3.0 license (https://creativecommons.org/licenses/by/3.0/).
Changes: only every third semitone from A1 to A7 is kept (25 notes per instrument); the Ogg Vorbis
audio itself is unchanged. The app pitch-shifts the nearest sample for the notes in between, and
adjusts the loudness of each instrument. `tools/extract-gm-samples.mjs` reproduces the files.

## Scale and pattern data

`app/src/main/assets/scales.json` is exported from the jazz-patterns project
(https://github.com/gkthiruvathukal/jazz-patterns, MIT License, same author).

## Libraries

The app links AndroidX, Jetpack Compose and Kotlin libraries, licensed under the Apache License 2.0.
