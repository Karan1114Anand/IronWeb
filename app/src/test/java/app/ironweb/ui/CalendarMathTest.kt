package app.ironweb.ui

import app.ironweb.domain.DayProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class CalendarMathTest {
    @Test fun weekMondayStartMidWeek() {
        val d = CalendarMath.weekDays(LocalDate.of(2026, 10, 14), DayOfWeek.MONDAY)
        assertEquals(7, d.size)
        assertEquals(LocalDate.of(2026, 10, 12), d.first())
        assertEquals(LocalDate.of(2026, 10, 18), d.last())
    }

    @Test fun weekSundayStartMidWeek() {
        val d = CalendarMath.weekDays(LocalDate.of(2026, 10, 14), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 10, 11), d.first())
        assertEquals(LocalDate.of(2026, 10, 17), d.last())
    }

    @Test fun weekBoundaries() {
        // Monday anchor on Monday stays; Sunday anchor belongs to the week that began the previous Monday.
        assertEquals(LocalDate.of(2026, 10, 12), CalendarMath.weekDays(LocalDate.of(2026, 10, 12), DayOfWeek.MONDAY).first())
        assertEquals(LocalDate.of(2026, 10, 12), CalendarMath.weekDays(LocalDate.of(2026, 10, 18), DayOfWeek.MONDAY).first())
        // Sunday anchor with a Sunday start begins that day; Saturday anchor with Sunday start ends it.
        assertEquals(LocalDate.of(2026, 10, 18), CalendarMath.weekDays(LocalDate.of(2026, 10, 18), DayOfWeek.SUNDAY).first())
        assertEquals(LocalDate.of(2026, 10, 24), CalendarMath.weekDays(LocalDate.of(2026, 10, 24), DayOfWeek.SUNDAY).last())
    }

    @Test fun weekCrossesYearBoundary() {
        val d = CalendarMath.weekDays(LocalDate.of(2026, 12, 31), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 12, 28), d.first())
        assertEquals(LocalDate.of(2027, 1, 3), d.last())
    }

    @Test fun monthStartingOnSundayWithSundayStartHasNoLeadingBlanks() {
        // February 2026 starts on a Sunday.
        val g = CalendarMath.monthGrid(YearMonth.of(2026, 2), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 2, 1), g.first())
        assertEquals(28, g.filterNotNull().size)
        assertEquals(28, g.size)
    }

    @Test fun monthStartingOnSundayWithMondayStartHasSixLeadingBlanks() {
        val g = CalendarMath.monthGrid(YearMonth.of(2026, 2), DayOfWeek.MONDAY)
        assertEquals(6, g.takeWhile { it == null }.size)
        assertEquals(LocalDate.of(2026, 2, 1), g[6])
        assertEquals(35, g.size)
    }

    @Test fun monthStartingOnMonday() {
        // June 2026 starts on a Monday.
        val g = CalendarMath.monthGrid(YearMonth.of(2026, 6), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 6, 1), g.first())
        assertEquals(35, g.size)
        assertEquals(5, g.takeLastWhile { it == null }.size)
    }

    @Test fun leapFebruary2028() {
        val g = CalendarMath.monthGrid(YearMonth.of(2028, 2), DayOfWeek.MONDAY)
        val days = g.filterNotNull()
        assertEquals(29, days.size)
        assertEquals(LocalDate.of(2028, 2, 29), days.last())
        assertEquals(1, g.takeWhile { it == null }.size) // 1 Feb 2028 is a Tuesday
        assertEquals(0, g.size % 7)
    }

    @Test fun sixRowMonth() {
        // August 2026 starts on Saturday: Monday start needs 5 blanks + 31 days = 36 -> 6 rows.
        val g = CalendarMath.monthGrid(YearMonth.of(2026, 8), DayOfWeek.MONDAY)
        assertEquals(42, g.size)
        assertEquals(5, g.takeWhile { it == null }.size)
        assertNull(g.last())
    }

    @Test fun everyGridIsWholeWeeksAndContiguous() {
        for (ws in DayOfWeek.entries) for (m in 1..12) {
            val ym = YearMonth.of(2027, m)
            val g = CalendarMath.monthGrid(ym, ws)
            assertEquals(0, g.size % 7)
            assertEquals(ym.lengthOfMonth(), g.filterNotNull().size)
            assertEquals(ws, g.indexOfFirst { it != null }.let { ym.atDay(1).dayOfWeek.minus(it.toLong()) })
            assertTrue(g.filterNotNull().zipWithNext().all { (a, b) -> b == a.plusDays(1) })
        }
    }

    @Test fun indicatorRules() {
        assertEquals(DayIndicator.EMPTY, CalendarMath.indicatorFor(DayProgress(0, 0)))
        assertEquals(DayIndicator.EMPTY, CalendarMath.indicatorFor(DayProgress(0, 3)))
        assertEquals(DayIndicator.EMPTY, CalendarMath.indicatorFor(DayProgress(4, 0)))
        assertEquals(DayIndicator.PARTIAL, CalendarMath.indicatorFor(DayProgress(4, 1)))
        assertEquals(DayIndicator.PARTIAL, CalendarMath.indicatorFor(DayProgress(4, 3)))
        assertEquals(DayIndicator.FILLED, CalendarMath.indicatorFor(DayProgress(4, 4)))
        assertEquals(DayIndicator.FILLED, CalendarMath.indicatorFor(DayProgress(1, 1)))
    }

    @Test fun plannedHoursFormat() {
        assertEquals("0.0 h", CalendarMath.formatHours(0, java.util.Locale.ROOT))
        assertEquals("3.5 h", CalendarMath.formatHours(210, java.util.Locale.ROOT))
        assertEquals("0.8 h", CalendarMath.formatHours(45, java.util.Locale.ROOT))
        assertEquals("1.0 h", CalendarMath.formatHours(60, java.util.Locale.ROOT))
        assertEquals("1.7 h", CalendarMath.formatHours(100, java.util.Locale.ROOT))
    }
}
