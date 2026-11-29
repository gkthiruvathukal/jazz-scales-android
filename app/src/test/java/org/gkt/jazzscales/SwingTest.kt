package org.gkt.jazzscales

import org.junit.Assert.assertEquals
import org.junit.Test

class SwingTest {
    private val feelRatios = SWING_FEELS.map { it.ratio }

    @Test fun straightEighthsAreEven() {
        assertEquals(0.5, advanceFraction(0, 16, 1.0), 1e-12)
        assertEquals(0.5, advanceFraction(1, 16, 1.0), 1e-12)
    }

    @Test fun tripletFeelIsTwoToOne() {
        assertEquals(2.0 / 3, advanceFraction(0, 16, 2.0), 1e-12)
        assertEquals(1.0 / 3, advanceFraction(1, 16, 2.0), 1e-12)
    }

    @Test fun dottedFeelIsThreeToOne() {
        assertEquals(0.75, advanceFraction(0, 16, 3.0), 1e-12)
        assertEquals(0.25, advanceFraction(1, 16, 3.0), 1e-12)
    }

    @Test fun everyFeelFillsExactlyOneBeatPerPair() {
        for (r in feelRatios) for (pair in 0 until 8) {
            val beat = advanceFraction(pair * 2, 16, r) + advanceFraction(pair * 2 + 1, 16, r)
            assertEquals("ratio $r", 1.0, beat, 1e-12)
        }
    }

    @Test fun sixteenNotesLoopInEightBeatsForEveryFeel() {
        for (r in feelRatios) {
            val total = (0 until 16).sumOf { advanceFraction(it, 16, r) }
            assertEquals("ratio $r", 8.0, total, 1e-9)
        }
    }

    @Test fun loneFinalDownbeatTakesWholeBeat() {
        assertEquals(1.0, advanceFraction(14, 15, 2.0), 1e-12)
        val total = (0 until 15).sumOf { advanceFraction(it, 15, 2.0) }
        assertEquals(8.0, total, 1e-9)
    }

    @Test fun swingLongNoteIsLonger() {
        for (r in feelRatios.filter { it > 1.0 }) {
            assertEquals("ratio $r", r, advanceFraction(0, 16, r) / advanceFraction(1, 16, r), 1e-9)
        }
    }

    @Test fun straightVelocityIsUniformAndIgnoresAccent() {
        assertEquals(BASE_VELOCITY, noteVelocity(0, 1.0, 60, 30))
        assertEquals(BASE_VELOCITY, noteVelocity(1, 1.0, 60, 30))
    }

    @Test fun swungOffBeatIsAccented() {
        assertEquals(100, noteVelocity(0, 2.0, 20, 100))
        assertEquals(120, noteVelocity(1, 2.0, 20, 100))
    }

    @Test fun velocityIsCappedAt127() {
        assertEquals(127, noteVelocity(1, 2.0, 60, 120))
    }
}
