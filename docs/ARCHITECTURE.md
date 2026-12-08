# Architecture

Models of the app **as it is**, not as we might like it to be. Update them in the same commit as any
change that affects them (see [Keeping this current](#keeping-this-current)). Diagrams are
[Mermaid](https://mermaid.js.org/), which GitHub draws.

1. [Components and data flow](#1-components-and-data-flow): what the parts are and where data comes from
2. [Playback sequence](#2-playback-sequence): what happens when you press Play
3. [Transport states](#3-transport-states): what the user can do, and when
4. [Domain model](#4-domain-model): the core concepts

## 1. Components and data flow

Thick-bordered boxes have no Android dependency. (`tools/make-demo-video.py` is not shown: it records a
built app in an emulator and feeds nothing into it.)

```mermaid
flowchart TB
    subgraph build["Prepared before the app is built"]
        patterns["jazz-patterns<br>Python / Abjad model"]
        fluid["FluidR3_GM soundfont<br>extract-gm-samples.mjs"]
        splendid["Splendid Grand Piano<br>converted with ffmpeg"]
    end

    subgraph assets["Assets in the APK"]
        json[("scales.json")]
        ogg[("16 instruments, Ogg")]
        pcm[("Splendid piano, PCM")]
        font[("Bravura font")]
    end

    subgraph ui["Screen (Compose)"]
        intro["Intro.kt<br>splash, terms, About"]
        main["MainActivity.kt<br>controls and screen state"]
        staff["Staff.kt<br>notation"]
        groups["ScaleGroups.kt<br>ThemeMode.kt"]:::shared
    end

    subgraph music["Music logic"]
        scales["Scales.kt<br>data, loader, interval patterns"]
        swing["Swing.kt<br>timing and velocity"]:::shared
        inst["Instruments.kt<br>list, release, loudness"]:::shared
    end

    subgraph audio["Audio"]
        player["SamplePlayer.kt<br>sequencer and mixer"]
        bank["SampleBank.kt<br>sample loading"]
        queue["NoteQueue.kt<br>highlight timing"]:::shared
    end

    prefs[("SharedPreferences")]
    out(["AudioTrack<br>speaker or headphones"])

    patterns --> json
    fluid --> ogg
    splendid --> pcm

    json --> scales
    ogg --> bank
    pcm --> bank
    font --> staff

    intro --> main
    scales --> main
    groups --> main
    main --> staff
    main <--> prefs
    main -- "notes and settings" --> player
    player -- "note now heard" --> main
    inst --> player
    swing --> player
    bank --> player
    player <--> queue
    player --> out

    classDef shared stroke-width:4px
```

## 2. Playback sequence

Three things run at once: the screen on the main thread, loading on a background thread, and mixing on
a high-priority render thread. Notes are mixed before they are heard, so each highlight is held in
`NoteQueue` until its first audio frame reaches the output.

```mermaid
sequenceDiagram
    actor User
    participant UI as Screen<br>(main thread)
    participant Player as SamplePlayer
    participant Render as Render thread
    participant Queue as NoteQueue
    participant Out as AudioTrack

    User->>UI: pick an instrument
    UI->>Player: prepare() on a background thread
    Player-->>UI: progress, then ready
    Note over UI: Play reads "Loading…" until ready

    User->>UI: Play
    UI->>Player: play(MIDI notes, onNote, onFinished)
    Player->>Render: start

    loop each block of 512 frames
        Render->>Render: schedule notes due, applying tempo, swing and octave
        Render->>Queue: add(start frame, note index)
        Render->>Out: write mixed audio
        Render->>Out: which frame is being heard?
        Out-->>Render: timestamp
        Render->>Queue: release(heard frame)
        Queue-->>UI: onNote(index)
        UI->>UI: highlight the note on the staff
    end

    Render-->>UI: onFinished()
```

The render thread reads tempo, loop, swing, accent, down-beat level and octave as it goes, which is why
they change while playing. The notes and the instrument are fixed for a run.

## 3. Transport states

```mermaid
stateDiagram-v2
    [*] --> Loading : app opens
    Loading --> Stopped : sound ready
    Stopped --> Playing : Play
    Playing --> Paused : Pause
    Paused --> Playing : Resume
    Playing --> Stopped : Stop, new notes, or end with Loop off
    Paused --> Stopped : Stop or new notes
    Stopped --> Loading : new instrument
    Playing --> Loading : new instrument
    Paused --> Loading : new instrument
```

"New notes" means a new key, scale or interval pattern. A sound already in memory passes through
`Loading` at once. If loading fails, the screen still leaves `Loading`.

## 4. Domain model

```mermaid
classDiagram
    direction LR
    class ScaleData {
        keys
        scales
        chart(key, scale)
    }
    class Chart {
        key
        scale
        chord
        intervals
    }
    class Note {
        letter
        accidental
        octave
        midi
        sharp and flat spellings
    }
    class IntervalPattern {
        id
        label
        skip
    }
    class Sequence {
        16 eighth notes
        labels
    }
    class Instrument {
        id
        label
        group
        octave
        releaseSeconds
    }
    class SampleBank {
        gain
        nearest(midi)
    }
    class Sample {
        data
        rateFactor
    }
    class Feel {
        id
        label
        ratio
    }

    ScaleData "1" *-- "many" Chart
    Chart "1" *-- "many" Note
    Chart ..> Sequence : sequenceForChart
    IntervalPattern ..> Sequence : shapes
    Sequence "1" o-- "16" Note
    Instrument ..> SampleBank : loaded as
    SampleBank "1" *-- "many" Sample : keyed by MIDI note
    Feel ..> Sequence : times playback of
```

- A `Sequence` is both what is drawn and what is played. Accidentals change only the spelling drawn.
- An instrument's octave and the Octave control change only playback.
- At most two `SampleBank`s are kept in memory.

## Design tensions

Known awkward points, recorded so they are not mistaken for intent. None is scheduled.

- **Playback state is held twice:** `playing`, `paused` and `loaded` in `JazzScalesApp`, and `running`
  and `paused` in `SamplePlayer`. The states in diagram 3 exist in no single type.
- **The screen holds everything:** `JazzScalesApp` owns settings, persistence and transport; there is no
  view model.
- **Portable logic is mixed with platform code:** `Scales.kt` holds the music logic together with an
  Android loader and `org.json`.
- **Nothing reacts to the app going to the background** or losing audio focus (see [TODO.md](../TODO.md)).

## Keeping this current

| If you change | Update |
| --- | --- |
| A source file, asset or build-time tool (add, remove, rename, new role) | Diagram 1, and the README overview if a main part changes |
| Threads, how audio is scheduled, or highlight timing | Diagram 2 |
| What Play, Pause or Stop do, loading, or what stops playback | Diagram 3 |
| A core type or its relationships | Diagram 4 |
| One of the design tensions | The list above |
