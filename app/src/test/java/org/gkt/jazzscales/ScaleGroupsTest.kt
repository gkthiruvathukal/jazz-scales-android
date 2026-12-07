package org.gkt.jazzscales

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ScaleGroupsTest {
    private val scales = ScaleData.parse(File("src/main/assets/scales.json").readText()).scales

    @Test fun everyScaleAppearsExactlyOnce() {
        assertEquals(scales.sorted(), groupScales(scales).flatMap { it.second }.sorted())
    }

    @Test fun familyNamesMatchTheData() {
        assertEquals(listOf(7, 7, 1, 11), groupScales(scales).map { it.second.size })
    }
}
