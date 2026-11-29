package org.gkt.jazzscales

const val BASE_VELOCITY = 100

/**
 * Fraction of a beat from the onset of eighth [index] to the next onset. Eighths come in pairs that
 * share a beat: the down-beat note is [index] even, the off-beat note odd. [ratio] is the long:short
 * ratio of the pair (1.0 straight, 2.0 triplet feel). The down-beat takes `ratio/(ratio+1)` of the
 * beat and the off-beat the rest, so a pair always adds up to exactly one beat. A lone final
 * down-beat (odd [count]) takes its whole beat, so a loop snaps to a beat boundary.
 */
fun advanceFraction(index: Int, count: Int, ratio: Double): Double {
    val long = if (ratio > 1.0) ratio / (ratio + 1.0) else 0.5
    val offBeat = index % 2 == 1
    return when {
        index == count - 1 && !offBeat -> 1.0
        offBeat -> 1.0 - long
        else -> long
    }
}

/**
 * MIDI velocity of eighth [index]. Straight playback is uniform; when swung the down-beat is
 * [downbeat] and the off-beat is [accent] louder (capped at 127), as in the web app.
 */
fun noteVelocity(index: Int, ratio: Double, accent: Int, downbeat: Int): Int = when {
    ratio <= 1.0 -> BASE_VELOCITY
    index % 2 == 1 -> minOf(127, downbeat + accent)
    else -> downbeat
}
