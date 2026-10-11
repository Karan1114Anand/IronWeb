package app.ironweb.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    private val today = LocalDate.of(2026, 10, 12)

    /** The [n] consecutive days ending on [end], inclusive. */
    private fun run(end: LocalDate, n: Int): Set<LocalDate> =
        (0 until n).map { end.minusDays(it.toLong()) }.toSet()

    @Test fun currentEmptyIsZero() = assertEquals(0, Streak.current(emptySet(), today))

    @Test fun currentOnlyTodayIsOne() = assertEquals(1, Streak.current(setOf(today), today))

    @Test fun currentTodayPlusFourPriorDaysIsFive() =
        assertEquals(5, Streak.current(run(today, 5), today))

    @Test fun currentTodayNotDoneDoesNotBreakYesterdayRun() {
        // Yesterday and the three days before it; today not yet completed.
        val done = run(today.minusDays(1), 4)
        assertEquals(4, Streak.current(done, today))
    }

    @Test fun currentGapOfOneDayIsZero() {
        // Last completion was two days ago: yesterday is missing, so the streak is broken.
        assertEquals(0, Streak.current(setOf(today.minusDays(2)), today))
    }

    @Test fun currentNonConsecutiveDatesBreakRun() {
        // Today and yesterday form a run of 2; the gap at today-2 stops the count.
        val done = setOf(today, today.minusDays(1), today.minusDays(3), today.minusDays(4))
        assertEquals(2, Streak.current(done, today))
    }

    @Test fun longestEmptyIsZero() = assertEquals(0, Streak.longest(emptySet()))

    @Test fun longestSingleDateIsOne() = assertEquals(1, Streak.longest(setOf(today)))

    @Test fun longestFindsBestRunAnywhere() {
        val threeRun = run(LocalDate.of(2026, 1, 3), 3) // Jan 1-3
        val fiveRun = run(LocalDate.of(2026, 2, 5), 5) // Feb 1-5
        assertEquals(5, Streak.longest(threeRun + fiveRun))
    }
}
