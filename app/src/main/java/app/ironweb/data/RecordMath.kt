package app.ironweb.data

import app.ironweb.data.db.BlockEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.data.db.toDomain
import app.ironweb.domain.Category
import app.ironweb.domain.Occurrence
import app.ironweb.domain.Occurrences
import app.ironweb.domain.Quests
import app.ironweb.domain.Xp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Pure date and record math behind [Repository]; JVM-testable. */
object RecordMath {
    fun weekStartOf(date: LocalDate, weekStart: DayOfWeek): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(weekStart))

    /** Today and future days are live; past days are frozen against block edits/deletes. */
    fun shouldRecompute(date: LocalDate, today: LocalDate): Boolean = !date.isBefore(today)

    /**
     * The day record for [date], or null when nothing is scheduled (no record is stored then).
     * Only completions of [scheduled] blocks count.
     */
    fun recordFor(
        date: LocalDate,
        scheduled: List<Occurrence>,
        completedIds: Set<Long>,
        multipliers: Map<Category, Double>,
        questsAllDone: Boolean,
    ): DayRecordEntity? {
        if (scheduled.isEmpty()) return null
        val done = scheduled.filter { it.block.id in completedIds }
        return DayRecordEntity(
            date = date.toString(),
            scheduled = scheduled.size,
            completed = done.size,
            taskXp = Xp.dayXp(scheduled.size, done.map { it.block.category }, multipliers),
            questBonus = if (questsAllDone) Quests.ALL_DONE_BONUS_XP else 0,
        )
    }

    /**
     * Week starts (sorted) of weeks that ended before [today], contain at least one of [recordDates],
     * and do not overlap any already awarded week (awarded weeks may use another alignment if the
     * week-start setting changed).
     */
    fun pendingWeeks(
        recordDates: Collection<LocalDate>,
        awardedWeekStarts: Collection<LocalDate>,
        today: LocalDate,
        weekStart: DayOfWeek,
    ): List<LocalDate> = recordDates
        .map { weekStartOf(it, weekStart) }
        .distinct()
        .filter { it.plusDays(6).isBefore(today) }
        .filter { ws -> awardedWeekStarts.none { kotlin.math.abs(ChronoUnit.DAYS.between(it, ws)) < 7 } }
        .sorted()

    /** Largest number of entries in [dates] (one per completion) falling in a single week. */
    fun maxPerWeek(dates: Collection<LocalDate>, weekStart: DayOfWeek): Int =
        dates.groupingBy { weekStartOf(it, weekStart) }.eachCount().values.maxOrNull() ?: 0

    /**
     * Occurrences on [date], sorted by start. Active blocks always count; an archived (deleted) block
     * only shows on a past day where it was completed ([completedIds]), so history stays visible
     * without resurrecting deleted series on later days.
     */
    fun scheduledOn(
        date: LocalDate,
        today: LocalDate,
        blocks: List<BlockEntity>,
        completedIds: Set<Long>,
    ): List<Occurrence> = blocks
        .filter { !it.archived || (date.isBefore(today) && it.id in completedIds) }
        .map { it.toDomain() }
        .filter { Occurrences.occursOn(it, date) }
        .sortedWith(compareBy({ it.startMinute }, { it.id }))
        .map { Occurrence(it, date) }
}
