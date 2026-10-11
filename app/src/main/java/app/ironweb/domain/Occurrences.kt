package app.ironweb.domain

import java.time.DayOfWeek
import java.time.LocalDate

object Occurrences {
    fun occursOn(block: Block, date: LocalDate): Boolean {
        val r = block.recurrence
        if (date.isBefore(r.startDate)) return false
        if (r.endDate != null && date.isAfter(r.endDate)) return false
        return when (r.type) {
            RecurrenceType.NONE -> date == r.startDate
            RecurrenceType.DAILY -> true
            RecurrenceType.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
            RecurrenceType.WEEKLY -> date.dayOfWeek == r.startDate.dayOfWeek
        }
    }

    /** Occurrences of [blocks] between [from] and [toInclusive], sorted by date then startMinute. */
    fun expand(blocks: List<Block>, from: LocalDate, toInclusive: LocalDate): List<Occurrence> {
        if (from.isAfter(toInclusive)) return emptyList()
        val out = mutableListOf<Occurrence>()
        var d = from
        while (!d.isAfter(toInclusive)) {
            blocks.forEach { if (occursOn(it, d)) out += Occurrence(it, d) }
            d = d.plusDays(1)
        }
        return out.sortedWith(compareBy({ it.date }, { it.block.startMinute }))
    }
}
