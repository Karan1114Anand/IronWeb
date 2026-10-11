package app.ironweb.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrencesTest {
    // 2026-01-05 is a Monday.
    private val monday = LocalDate.of(2026, 1, 5)

    private fun block(
        id: Long,
        type: RecurrenceType,
        start: Int = 540,
        end: Int = 600,
        endDate: LocalDate? = null,
    ) = Block(id, "t$id", start, end, Category.WORK, Recurrence(type, monday, endDate))

    @Test fun noneOccursOnlyOnItsDate() {
        val b = block(1, RecurrenceType.NONE)
        assertTrue(Occurrences.occursOn(b, monday))
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 6)))
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 12)))
    }

    @Test fun dailyOccursEveryDayFromStartNotBefore() {
        val b = block(1, RecurrenceType.DAILY)
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 4)))
        assertTrue(Occurrences.occursOn(b, monday))
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 10)))
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 3, 1)))
    }

    @Test fun weekdaysSkipsSaturdayAndSunday() {
        val b = block(1, RecurrenceType.WEEKDAYS)
        assertTrue(Occurrences.occursOn(b, monday))
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 9))) // Friday
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 10))) // Saturday
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 11))) // Sunday
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 12))) // Monday
    }

    @Test fun weeklyOccursOnlyOnSameWeekday() {
        val b = block(1, RecurrenceType.WEEKLY)
        assertTrue(Occurrences.occursOn(b, monday))
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 6))) // Tuesday
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 12)))
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 19)))
    }

    @Test fun endDateIsInclusiveAndLaterDatesExcluded() {
        val b = block(1, RecurrenceType.DAILY, endDate = LocalDate.of(2026, 1, 7))
        assertTrue(Occurrences.occursOn(b, LocalDate.of(2026, 1, 7)))
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 8)))
        assertFalse(Occurrences.occursOn(b, LocalDate.of(2026, 1, 20)))
    }

    @Test fun expandDailyOverWeekReturnsSevenSortedOccurrences() {
        val b = block(1, RecurrenceType.DAILY)
        val out = Occurrences.expand(listOf(b), monday, LocalDate.of(2026, 1, 11))
        assertEquals(7, out.size)
        assertEquals((0L..6L).map { monday.plusDays(it) }, out.map { it.date })
        assertTrue(out.all { it.block == b })
    }

    @Test fun expandWithFromAfterToReturnsEmpty() {
        val b = block(1, RecurrenceType.DAILY)
        assertEquals(emptyList<Occurrence>(), Occurrences.expand(listOf(b), LocalDate.of(2026, 1, 11), monday))
    }

    @Test fun expandSortsSameDayBlocksByStartMinute() {
        val late = block(1, RecurrenceType.DAILY, start = 600, end = 660)
        val early = block(2, RecurrenceType.DAILY, start = 540, end = 570)
        val out = Occurrences.expand(listOf(late, early), monday, monday)
        assertEquals(listOf(2L, 1L), out.map { it.block.id })
        assertEquals(listOf(monday, monday), out.map { it.date })
    }
}
