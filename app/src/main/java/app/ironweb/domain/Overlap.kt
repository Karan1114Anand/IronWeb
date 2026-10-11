package app.ironweb.domain

object Overlap {
    /** Back-to-back blocks (one ends exactly when the other starts) do not overlap. */
    fun overlaps(a: Block, b: Block) = a.startMinute < b.endMinute && b.startMinute < a.endMinute

    /** Ids of every block that overlaps at least one other block in [blocks]. */
    fun overlappingIds(blocks: List<Block>): Set<Long> {
        val out = mutableSetOf<Long>()
        for (i in blocks.indices) for (j in i + 1 until blocks.size)
            if (overlaps(blocks[i], blocks[j])) { out += blocks[i].id; out += blocks[j].id }
        return out
    }
}
