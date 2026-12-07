package org.gkt.jazzscales

// Scale families, in the order of the web app's SCALE_GROUPS (`main.ts`).
private val SCALE_FAMILIES = listOf(
    "Major scale modes" to listOf(
        "Major (Ionian)", "Dorian", "Phrygian", "Lydian", "Dominant 7th (Mixolydian)", "Natural Minor (Aeolian)", "Locrian",
    ),
    "Melodic minor modes" to listOf(
        "Melodic Minor (Jazz)", "Dorian b2", "Lydian Augmented", "Lydian Dominant", "Mixolydian b6",
        "Half-Dim #2 (Locrian ♮2)", "Altered",
    ),
    "Harmonic minor modes" to listOf("Harmonic Minor"),
)

/** [scales] under family headings; any scale without a family goes to "Other scales", so none is dropped. */
fun groupScales(scales: List<String>): List<Pair<String, List<String>>> {
    val families = SCALE_FAMILIES.map { (label, names) -> label to names.filter { it in scales } }
    val grouped = families.flatMap { it.second }.toSet()
    return (families + ("Other scales" to scales.filter { it !in grouped })).filter { it.second.isNotEmpty() }
}
