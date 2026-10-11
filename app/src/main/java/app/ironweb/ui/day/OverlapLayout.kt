package app.ironweb.ui.day

import app.ironweb.domain.Block

/** Column [index] of [count] equal columns in the block's overlap group. */
data class ColumnSlot(val index: Int, val count: Int)

object OverlapLayout {
    /**
     * Splits blocks into groups of transitively overlapping blocks; inside a group each block takes the
     * first column that is free at its start, and every block of the group shares the group's column
     * count. Back-to-back blocks do not overlap.
     */
    fun columns(blocks: List<Block>): Map<Long, ColumnSlot> {
        val out = LinkedHashMap<Long, ColumnSlot>()
        val sorted = blocks.sortedWith(compareBy({ it.startMinute }, { it.endMinute }, { it.id }))
        var group = mutableListOf<Pair<Long, Int>>()
        val columnEnds = mutableListOf<Int>()
        var groupEnd = Int.MIN_VALUE

        fun flush() {
            group.forEach { (id, col) -> out[id] = ColumnSlot(col, columnEnds.size) }
            group = mutableListOf()
            columnEnds.clear()
        }

        for (b in sorted) {
            if (b.startMinute >= groupEnd) flush()
            val col = columnEnds.indexOfFirst { it <= b.startMinute }.takeIf { it >= 0 }
                ?: columnEnds.size.also { columnEnds += 0 }
            columnEnds[col] = b.endMinute
            group += b.id to col
            groupEnd = maxOf(groupEnd, b.endMinute)
        }
        flush()
        return out
    }
}
