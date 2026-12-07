package org.gkt.jazzscales

/**
 * A playable sound. [octave] is the sensible default playback transposition (basses drop two octaves,
 * low horns one), since the notation sits in the treble staff; it only shifts the audio.
 * [releaseSeconds] is how quickly a note fades once its duration is over; null means the note rings
 * out naturally (the piano). Mirrors the instrument list of the web app (`main.ts`).
 */
data class Instrument(
    val id: String,
    val label: String,
    val group: String,
    val octave: Int,
    val releaseSeconds: Double?,
) {
    /** The piano is bundled as raw PCM; every other instrument is a folder of Ogg Vorbis samples. */
    val isPiano get() = id == PIANO_ID

    companion object { const val PIANO_ID = "piano" }
}

// Keep the non-piano ids in sync with tools/extract-gm-samples.mjs.
val INSTRUMENTS = listOf(
    Instrument(Instrument.PIANO_ID, "Grand Piano (Splendid)", "Keys & Mallets", 0, null),
    Instrument("acoustic_grand_piano", "Acoustic Grand Piano", "Keys & Mallets", 0, null),
    Instrument("electric_piano_1", "Electric Piano", "Keys & Mallets", 0, 0.25),
    Instrument("vibraphone", "Vibraphone", "Keys & Mallets", 0, 0.5),
    Instrument("marimba", "Marimba", "Keys & Mallets", 0, 0.2),
    Instrument("acoustic_guitar_nylon", "Nylon Guitar", "Guitar", 0, 0.2),
    Instrument("electric_guitar_jazz", "Jazz Guitar", "Guitar", 0, 0.15),
    Instrument("acoustic_bass", "Upright Bass", "Bass", -2, 0.12),
    Instrument("electric_bass_finger", "Electric Bass", "Bass", -2, 0.12),
    Instrument("fretless_bass", "Fretless Bass", "Bass", -2, 0.12),
    Instrument("trumpet", "Trumpet", "Horns & Winds", 0, 0.08),
    Instrument("muted_trumpet", "Muted Trumpet", "Horns & Winds", 0, 0.08),
    Instrument("trombone", "Trombone", "Horns & Winds", -1, 0.08),
    Instrument("alto_sax", "Alto Sax", "Horns & Winds", 0, 0.08),
    Instrument("tenor_sax", "Tenor Sax", "Horns & Winds", -1, 0.08),
    Instrument("flute", "Flute", "Horns & Winds", 0, 0.08),
    Instrument("clarinet", "Clarinet", "Horns & Winds", 0, 0.08),
)

/**
 * Gain for a note that has been held for [age] frames: 1 until [gate] frames (the note's duration),
 * then a linear fade to 0 over [release] frames. A gate of Int.MAX_VALUE never fades.
 */
fun releaseGain(age: Int, gate: Int, release: Int): Float {
    if (age <= gate) return 1f
    val over = age.toLong() - gate
    return if (over >= release) 0f else 1f - over.toFloat() / release
}

/**
 * Some FluidR3 recordings above an instrument's range are digital silence. They are left out, so those
 * notes are pitch-shifted from the nearest real recording. "Silent" means below about -60 dBFS.
 */
fun isSilent(pcm: ShortArray): Boolean = pcm.none { it >= 33 || it <= -33 }

/** Loudness of the piano samples (median RMS of the first half second); the other sounds are matched to it. */
const val REFERENCE_RMS = 0.146

/** Highest level (fraction of full scale) a boosted sample may reach, so matching loudness can never clip. */
const val PEAK_CEILING = 0.9

/**
 * Gain that brings an instrument whose samples have the given median RMS to [REFERENCE_RMS], limited so
 * that its loudest sample ([peak], fraction of full scale) stays under [PEAK_CEILING]. The FluidR3 samples
 * are recorded far quieter than the piano, so boosts of 5-9x are normal.
 */
fun loudnessGain(medianRms: Double, peak: Double): Double {
    if (medianRms <= 1e-6 || peak <= 1e-6) return 1.0
    return (REFERENCE_RMS / medianRms).coerceIn(0.25, 16.0).coerceAtMost(PEAK_CEILING / peak)
}
