package org.gkt.jazzscales

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class InstrumentsTest {
    private val assets = File("src/main/assets")

    @Test fun idsAreUniqueAndThePianoComesFirst() {
        assertEquals(INSTRUMENTS.size, INSTRUMENTS.map { it.id }.toSet().size)
        assertTrue(INSTRUMENTS.first().isPiano)
        assertEquals(1, INSTRUMENTS.count { it.isPiano })
    }

    @Test fun groupsAndDefaultOctavesFollowTheWebApp() {
        assertEquals(
            listOf("Keys & Mallets", "Guitar", "Bass", "Horns & Winds"),
            INSTRUMENTS.map { it.group }.distinct(),
        )
        for (i in INSTRUMENTS) when (i.group) {
            "Bass" -> assertEquals(i.id, -2, i.octave)
            else -> assertEquals(i.id, if (i.id == "trombone" || i.id == "tenor_sax") -1 else 0, i.octave)
        }
    }

    @Test fun everyInstrumentHasItsSamplesInTheAssets() {
        for (i in INSTRUMENTS) {
            if (i.isPiano) {
                assertTrue("piano samples", (assets.resolve("piano").list() ?: emptyArray()).any { it.endsWith(".pcm") })
            } else {
                val files = assets.resolve("instruments/${i.id}").list()?.filter { it.endsWith(".ogg") } ?: emptyList()
                assertEquals("${i.id} should have 25 samples (A1..A7 every 3 semitones)", 25, files.size)
                assertEquals((33..105 step 3).toList(), files.map { it.removeSuffix(".ogg").toInt() }.sorted())
            }
        }
    }

    @Test fun silentRecordingsAreRecognised() {
        assertTrue(isSilent(ShortArray(100)))
        assertTrue(isSilent(shortArrayOf(0, 32, -32)))
        assertFalse(isSilent(shortArrayOf(0, 33)))
        assertFalse(isSilent(shortArrayOf(Short.MIN_VALUE)))
    }

    @Test fun noteReleaseHoldsThenFadesLinearly() {
        assertEquals(1f, releaseGain(0, 1000, 400), 0f)
        assertEquals(1f, releaseGain(1000, 1000, 400), 0f)   // still full at the gate
        assertEquals(0.75f, releaseGain(1100, 1000, 400), 1e-6f)
        assertEquals(0.5f, releaseGain(1200, 1000, 400), 1e-6f)
        assertEquals(0f, releaseGain(1400, 1000, 400), 0f)   // finished
        assertEquals(0f, releaseGain(5000, 1000, 400), 0f)
    }

    @Test fun aNoteWithNoGateNeverFades() {
        assertEquals(1f, releaseGain(Int.MAX_VALUE - 1, Int.MAX_VALUE, 100), 0f)
        assertEquals(1f, releaseGain(2_000_000_000, Int.MAX_VALUE, 100), 0f)
    }

    @Test fun releaseGainDoesNotOverflowNearIntMax() {
        assertEquals(0f, releaseGain(Int.MAX_VALUE, 0, 100), 0f)
    }

    @Test fun loudnessGainMatchesTheReferenceLevel() {
        assertEquals(1.0, loudnessGain(REFERENCE_RMS, 0.3), 1e-9)
        assertEquals(2.0, loudnessGain(REFERENCE_RMS / 2, 0.1), 1e-9)
        assertEquals(0.5, loudnessGain(REFERENCE_RMS * 2, 0.3), 1e-9)
    }

    @Test fun loudnessGainNeverPushesThePeakPastTheCeiling() {
        val g = loudnessGain(0.02, 0.2)            // rms alone would want 7.3x, peak allows 4.5x
        assertEquals(PEAK_CEILING / 0.2, g, 1e-9)
        assertTrue(0.2 * g <= PEAK_CEILING + 1e-9)
    }

    @Test fun loudnessGainHandlesSilence() {
        assertEquals(1.0, loudnessGain(0.0, 0.0), 0.0)
        assertFalse(loudnessGain(1e-9, 0.5).isNaN())
    }
}
