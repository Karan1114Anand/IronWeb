package app.ironweb.ui.home

import app.ironweb.data.BlockItem

/**
 * The block to show as "next": [inProgress] when start <= now < end, else the next one to start.
 * [minutes] counts down to the end of an in-progress block, or to the start of an upcoming one.
 */
data class NextUp(val item: BlockItem, val inProgress: Boolean, val minutes: Int)

object NextBlock {
    /** Pure selection shared by the Today screen and the widgets. Completed blocks are skipped. */
    fun select(items: List<BlockItem>, nowMinute: Int): NextUp? {
        val open = items.filter { !it.completed }.sortedWith(compareBy({ it.block.startMinute }, { it.block.endMinute }))
        open.firstOrNull { it.block.startMinute <= nowMinute && nowMinute < it.block.endMinute }
            ?.let { return NextUp(it, true, it.block.endMinute - nowMinute) }
        return open.firstOrNull { it.block.startMinute > nowMinute }
            ?.let { NextUp(it, false, it.block.startMinute - nowMinute) }
    }
}
