package org.gkt.jazzscales

import android.content.Context
import org.json.JSONObject

/** One spelled note, mirroring an entry of `scales.json` (exported by the Python/Abjad model). */
data class Note(
    val letter: Char,       // 'C'..'B'
    val accidental: String, // "", "#", "b"
    val octave: Int,
    val midi: Int,
    // Enharmonic alternates. Only black keys differ (no B#/Cb or double accidentals in the data),
    // so the octave is the same in every spelling.
    val sharpLetter: Char = letter,
    val sharpAccidental: String = accidental,
    val flatLetter: Char = letter,
    val flatAccidental: String = accidental,
)

/** Which spelling to show for black-key notes. Playback is unaffected. */
enum class Accidentals(val label: String) {
    Auto("Auto"), Sharps("Sharps"), Flats("Flats");

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: Auto
    }
}

fun Note.spelled(prefer: Accidentals): Note = when (prefer) {
    Accidentals.Auto -> this
    Accidentals.Sharps -> copy(letter = sharpLetter, accidental = sharpAccidental)
    Accidentals.Flats -> copy(letter = flatLetter, accidental = flatAccidental)
}

data class Chart(
    val key: String,
    val scale: String,
    val intervals: List<String>,
    val notes: List<Note>,
    val chord: String,      // chord symbol that matches the scale, e.g. "Dbm7b5"
)

/** Chord symbol for display: root accidentals and alterations (b5, #11) use ♭ and ♯. */
fun prettyChord(chord: String): String =
    chord.replace(Regex("(?<=^[A-G])b"), "♭").replace(Regex("b(?=\\d)"), "♭").replace('#', '♯')

class ScaleData(val keys: List<String>, val scales: List<String>, val charts: List<Chart>) {
    fun chart(key: String, scale: String): Chart? = charts.firstOrNull { it.key == key && it.scale == scale }

    companion object {
        fun load(context: Context): ScaleData =
            parse(context.assets.open("scales.json").bufferedReader().use { it.readText() })

        /** Parses `scales.json`; separate from [load] so it can run in plain JVM unit tests. */
        fun parse(text: String): ScaleData {
            val root = JSONObject(text)
            val keys = root.getJSONArray("keys").let { a -> List(a.length()) { a.getString(it) } }
            val scales = root.getJSONArray("scales").let { a -> List(a.length()) { a.getJSONObject(it).getString("name") } }
            val charts = root.getJSONArray("charts").let { a ->
                List(a.length()) { i ->
                    val c = a.getJSONObject(i)
                    val notes = c.getJSONArray("notes").let { n ->
                        List(n.length()) { j ->
                            val o = n.getJSONObject(j)
                            Note(
                                o.getString("name")[0], o.getString("accidental"), o.getInt("octave"), o.getInt("midi"),
                                o.getString("sharp_name")[0], o.getString("sharp_accidental"),
                                o.getString("flat_name")[0], o.getString("flat_accidental"),
                            )
                        }
                    }
                    val iv = c.getJSONArray("intervals").let { n -> List(n.length()) { n.getString(it) } }
                    Chart(c.getString("key"), c.getString("scale"), iv, notes, c.getString("chord"))
                }
            }
            return ScaleData(keys, scales, charts)
        }
    }
}

/** Swing feel presets: long:short ratio of an eighth-note pair (after Ethan Iverson's "Take a Swing at It"). */
data class Feel(val id: String, val label: String, val ratio: Double)

val SWING_FEELS = listOf(
    Feel("straight", "Straight (1:1)", 1.0),
    Feel("5-based", "5-based (3:2)", 3.0 / 2),
    Feel("triplet", "Triplet (2:1)", 2.0),
    Feel("dotted", "Dotted (3:1)", 3.0),
    Feel("7-based", "7-based (4:3)", 4.0 / 3),
    Feel("9-based", "9-based (5:4)", 5.0 / 4),
)

data class IntervalPattern(val id: String, val label: String, val skip: Int)

val INTERVAL_PATTERNS = listOf(
    IntervalPattern("steps", "Steps", 1),
    IntervalPattern("seconds", "Seconds", 1),
    IntervalPattern("thirds", "Thirds", 2),
    IntervalPattern("fourths", "Fourths", 3),
    IntervalPattern("fifths", "Fifths", 4),
    IntervalPattern("sixths", "Sixths", 5),
    IntervalPattern("sevenths", "Sevenths", 6),
)

data class Sequence(val notes: List<Note>, val labels: List<String>)

/** Port of `sequence.ts`: a two-measure (16 eighth-note) phrase that loops cleanly. */
fun sequenceForChart(chart: Chart, patternId: String): Sequence {
    val pattern = INTERVAL_PATTERNS.firstOrNull { it.id == patternId } ?: INTERVAL_PATTERNS[0]

    // Drop a trailing octave duplicate (C..C5); octatonics have none.
    val degrees = chart.notes.let {
        if (it.size > 1 && it.last().midi == it.first().midi + 12) it.dropLast(1) else it
    }
    val m = degrees.size
    fun wrap(d: Int) = ((d % m) + m) % m
    fun degreeNote(d: Int): Note {
        val octave = Math.floorDiv(d, m)
        val base = degrees[wrap(d)]
        return base.copy(octave = base.octave + octave, midi = base.midi + 12 * octave)
    }

    val k = pattern.skip
    val idx: List<Int> = when {
        pattern.id == "steps" -> (0..8).toList() + (7 downTo 1).toList()
        pattern.id == "seconds" -> (0..7).flatMap { listOf(it, it - 1) }
        m >= 5 -> listOf(0, 1, 2, 3, 4, 3, 2, 1).flatMap { listOf(it, it + k) }
        else -> generateSequence(0) { it + 1 }.flatMap { sequenceOf(it, it + k) }.take(16).toList()
    }

    val notes = idx.map(::degreeNote)
    val labels = if (pattern.id == "steps") {
        idx.mapIndexed { i, d ->
            if (i == 0) "-" else chart.intervals.getOrElse(minOf(idx[i - 1], d) % m) { "" }
        }
    } else {
        idx.map { (wrap(it) + 1).toString() }
    }
    return Sequence(notes, labels)
}
