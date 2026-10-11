package app.ironweb.domain

import java.time.LocalDate

object Streak {
    /**
     * Consecutive completed days ending today, or ending yesterday if today is not yet done.
     * An undone today never breaks the streak.
     */
    fun current(completedDates: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in completedDates) today else today.minusDays(1)
        var n = 0
        while (day in completedDates) { n++; day = day.minusDays(1) }
        return n
    }

    /** Length of the longest run of consecutive completed days anywhere in [completedDates]. */
    fun longest(completedDates: Set<LocalDate>): Int {
        var best = 0
        for (d in completedDates) {
            if (d.minusDays(1) in completedDates) continue // not a run start
            var n = 0
            var x = d
            while (x in completedDates) { n++; x = x.plusDays(1) }
            best = maxOf(best, n)
        }
        return best
    }
}
