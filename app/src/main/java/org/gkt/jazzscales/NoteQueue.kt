package org.gkt.jazzscales

/** Notes that have been mixed but not yet heard, in the order they start. */
class NoteQueue {
    private val notes = ArrayDeque<Pair<Long, Int>>()

    /** Note [index] starts at output frame [startFrame]. */
    fun add(startFrame: Long, index: Int) = notes.addLast(startFrame to index)

    /** Reports, in order, every note that has started by [heardFrame]. */
    fun release(heardFrame: Long, onNote: (Int) -> Unit) {
        while (notes.isNotEmpty() && notes.first().first <= heardFrame) onNote(notes.removeFirst().second)
    }
}
