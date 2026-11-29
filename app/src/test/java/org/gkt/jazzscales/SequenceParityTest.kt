package org.gkt.jazzscales

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Checks that the Kotlin port of `sequence.ts` (`sequenceForChart`) builds exactly the same notes and
 * labels as the web app, for every scale x key x interval pattern. The expected values are generated
 * from the web app's real code by `tools/gen-sequence-fixtures.mjs`; regenerate and commit them when
 * `scales.json` or `sequence.ts` changes.
 */
class SequenceParityTest {
    private val scalesFile = File("src/main/assets/scales.json")
    private val fixture = JSONObject(
        javaClass.getResourceAsStream("/sequence-fixtures.json")!!.bufferedReader().use { it.readText() }
    )
    private val cases = fixture.getJSONObject("cases")

    /** Same encoding as the generator: every field of scales.json, in the same order. */
    private fun encode(n: Note) =
        "${n.letter}|${n.accidental}|${n.octave}|${n.midi}|${n.sharpLetter}|${n.sharpAccidental}|${n.flatLetter}|${n.flatAccidental}"

    @Test fun fixtureMatchesTheAppsScalesJson() {
        val sha = MessageDigest.getInstance("SHA-256").digest(scalesFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "scales.json changed since the fixture was generated; run: node tools/gen-sequence-fixtures.mjs",
            fixture.getString("scalesSha256"), sha,
        )
    }

    @Test fun coversEveryScaleKeyAndPattern() {
        val data = ScaleData.parse(scalesFile.readText())
        assertEquals(26, data.scales.size)
        assertEquals(14, data.keys.size)
        assertEquals(7, INTERVAL_PATTERNS.size)
        assertEquals(26 * 14 * 7, fixture.getInt("count"))
        assertEquals(
            "pattern ids must match the web app",
            (0 until fixture.getJSONArray("patterns").length()).map { fixture.getJSONArray("patterns").getString(it) },
            INTERVAL_PATTERNS.map { it.id },
        )
    }

    @Test fun kotlinSequencesMatchTheWebApp() {
        val data = ScaleData.parse(scalesFile.readText())
        val failures = mutableListOf<String>()
        var checked = 0
        for (chart in data.charts) for (p in INTERVAL_PATTERNS) {
            val id = "${chart.key}|${chart.scale}|${p.id}"
            val expected = cases.optJSONObject(id)
            if (expected == null) { failures += "$id: missing from fixture"; continue }
            val seq = sequenceForChart(chart, p.id)
            val notes = seq.notes.map(::encode)
            val expNotes = expected.getString("notes").split(";")
            val labels = seq.labels
            val expLabels = expected.getString("labels").split(";")
            checked++
            if (notes.size != expNotes.size || labels.size != expLabels.size) {
                failures += "$id: length ${notes.size}/${labels.size}, expected ${expNotes.size}/${expLabels.size}"
                continue
            }
            for (i in notes.indices) {
                if (notes[i] != expNotes[i]) failures += "$id: note $i is ${notes[i]}, expected ${expNotes[i]}"
                if (labels[i] != expLabels[i]) failures += "$id: label $i is '${labels[i]}', expected '${expLabels[i]}'"
            }
        }
        assertEquals("every chart should be checked", 26 * 14 * 7, checked)
        assertTrue(
            "${failures.size} differences from the web app, first ${minOf(15, failures.size)}:\n" +
                failures.take(15).joinToString("\n"),
            failures.isEmpty(),
        )
    }
}
