package app.ironweb.ui.editor

import app.ironweb.domain.Block
import app.ironweb.ui.TimeFormat
import java.time.LocalDate

/** Pure rules for the block editor. Messages are shown inline as written. */
object EditorValidation {
    const val TITLE_BLANK = "Enter a title."
    const val END_NOT_AFTER_START = "End time must be after the start time."
    const val START_BEFORE_DAY = "Start time can't be before midnight."
    const val END_AFTER_DAY = "End time can't be later than the end of the day."
    const val REPEAT_END_BEFORE_START = "The repeat end date can't be before the first day."

    fun validate(title: String, start: Int, end: Int): List<String> = buildList {
        if (title.isBlank()) add(TITLE_BLANK)
        if (end <= start) add(END_NOT_AFTER_START)
        if (start < 0) add(START_BEFORE_DAY)
        if (end > 1440) add(END_AFTER_DAY)
    }

    fun validateRepeatEnd(startDate: LocalDate, endDate: LocalDate?): String? =
        if (endDate != null && endDate.isBefore(startDate)) REPEAT_END_BEFORE_START else null

    /**
     * Non-blocking warning: "Overlaps Morning run, 07:00–07:45" (plus "and N more").
     * [others] must not contain the edited block. Back-to-back blocks do not overlap.
     */
    fun overlapWarning(start: Int, end: Int, others: List<Block>, is24h: Boolean): String? {
        if (end <= start) return null
        val hits = others.filter { it.startMinute < end && start < it.endMinute }
            .sortedWith(compareBy({ it.startMinute }, { it.endMinute }))
        val first = hits.firstOrNull() ?: return null
        val base = "Overlaps ${first.title}, ${TimeFormat.range(first.startMinute, first.endMinute, is24h)}"
        return if (hits.size == 1) base else "$base, and ${hits.size - 1} more"
    }
}
