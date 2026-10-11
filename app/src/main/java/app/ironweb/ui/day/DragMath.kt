package app.ironweb.ui.day

import kotlin.math.roundToInt

data class MoveTarget(val start: Int, val end: Int)

/** Pure math for drag-to-move on the timeline. */
object DragMath {
    const val STEP = 15
    const val DAY = 1440

    /**
     * Moves a block of [durationMinutes] that starts at [startMinute] by [deltaPx]: the new start snaps
     * to the nearest [STEP] minutes, the duration is kept and the block stays within 0..[DAY].
     */
    fun snap(startMinute: Int, deltaPx: Float, pxPerMinute: Float, durationMinutes: Int): MoveTarget {
        val deltaMin = if (pxPerMinute > 0f) deltaPx / pxPerMinute else 0f
        val raw = startMinute + deltaMin
        val snapped = (raw / STEP).roundToInt() * STEP
        val start = snapped.coerceIn(0, (DAY - durationMinutes).coerceAtLeast(0))
        return MoveTarget(start, start + durationMinutes)
    }
}
