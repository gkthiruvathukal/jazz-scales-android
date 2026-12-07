package org.gkt.jazzscales

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteQueueTest {
    @Test fun notesAreReportedOnlyOnceHeard() {
        val queue = NoteQueue()
        val heard = mutableListOf<Int>()
        queue.add(0, 0)
        queue.add(1000, 1)
        queue.add(2000, 2)

        queue.release(999) { heard += it }
        assertEquals(listOf(0), heard)
        queue.release(2000) { heard += it }
        assertEquals(listOf(0, 1, 2), heard)
        queue.release(3000) { heard += it }
        assertEquals(listOf(0, 1, 2), heard)
    }
}
