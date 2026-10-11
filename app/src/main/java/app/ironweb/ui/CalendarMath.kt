package app.ironweb.ui

import app.ironweb.data.BlockItem
import app.ironweb.domain.DayProgress
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** How much of a day's plan is done: drives the Month cell shape and the Week day mark. */
enum class DayIndicator { EMPTY, PARTIAL, FILLED }

/** Pure calendar helpers shared by the Week and Month screens. */
object CalendarMath {
    /** The seven days of the week containing [anchor], beginning on [weekStart]. */
    fun weekDays(anchor: LocalDate, weekStart: DayOfWeek): List<LocalDate> {
        val first = anchor.with(TemporalAdjusters.previousOrSame(weekStart))
        return List(7) { first.plusDays(it.toLong()) }
    }

    /** Days of [month] padded with nulls to whole weeks; the first row starts on [weekStart]. */
    fun monthGrid(month: YearMonth, weekStart: DayOfWeek): List<LocalDate?> {
        val lead = (month.atDay(1).dayOfWeek.value - weekStart.value + 7) % 7
        val days = List(month.lengthOfMonth()) { month.atDay(it + 1) }
        val cells = List(lead) { null } + days
        return cells + List((7 - cells.size % 7) % 7) { null }
    }

    fun indicatorFor(p: DayProgress): DayIndicator = when {
        p.scheduled <= 0 || p.completed <= 0 -> DayIndicator.EMPTY
        p.completed >= p.scheduled -> DayIndicator.FILLED
        else -> DayIndicator.PARTIAL
    }

    fun plannedMinutes(items: List<BlockItem>): Int = items.sumOf { it.block.durationMinutes }

    /** "3.5 h" */
    fun formatHours(minutes: Int, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f h", minutes / 60.0)

    fun plannedHours(items: List<BlockItem>, locale: Locale = Locale.getDefault()): String =
        formatHours(plannedMinutes(items), locale)
}
