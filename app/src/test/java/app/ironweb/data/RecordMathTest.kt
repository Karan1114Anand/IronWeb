package app.ironweb.data

import app.ironweb.data.db.BlockEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Occurrence
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate

class RecordMathTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val ones = Category.values().associateWith { 1.0 }
    private val day = d("2026-10-12")

    private fun occ(id: Long, cat: Category = Category.WORK) = Occurrence(
        Block(id, "b$id", 60 * id.toInt(), 60 * id.toInt() + 30, cat, Recurrence(RecurrenceType.DAILY, d("2026-01-01"))),
        day,
    )

    // --- weekStartOf across the 2025/2026 year boundary (2026-01-01 is a Thursday) ---
    @Test fun mondayWeekOfNewYearsDayStartsInPreviousYear() =
        assertEquals(d("2025-12-29"), RecordMath.weekStartOf(d("2026-01-01"), MONDAY))
    @Test fun sundayWeekOfNewYearsDayStartsInPreviousYear() =
        assertEquals(d("2025-12-28"), RecordMath.weekStartOf(d("2026-01-01"), SUNDAY))
    @Test fun mondayWeekSundayBelongsToPrecedingMonday() =
        assertEquals(d("2025-12-29"), RecordMath.weekStartOf(d("2026-01-04"), MONDAY))
    @Test fun sundayWeekSundayStartsItsOwnWeek() =
        assertEquals(d("2026-01-04"), RecordMath.weekStartOf(d("2026-01-04"), SUNDAY))
    @Test fun mondayIsItsOwnMondayWeekStart() =
        assertEquals(d("2025-12-29"), RecordMath.weekStartOf(d("2025-12-29"), MONDAY))
    @Test fun saturdayBeforeYearEndSundayWeek() =
        assertEquals(d("2025-12-21"), RecordMath.weekStartOf(d("2025-12-27"), SUNDAY))

    // --- past-day freeze ---
    @Test fun pastDayIsFrozen() = assertFalse(RecordMath.shouldRecompute(d("2026-10-11"), day))
    @Test fun todayRecomputes() = assertTrue(RecordMath.shouldRecompute(day, day))
    @Test fun futureRecomputes() = assertTrue(RecordMath.shouldRecompute(d("2026-10-13"), day))
    @Test fun lastYearIsFrozen() = assertFalse(RecordMath.shouldRecompute(d("2025-12-31"), d("2026-01-01")))

    // --- recordFor ---
    @Test fun emptyDayHasNoRecord() = assertNull(RecordMath.recordFor(day, emptyList(), emptySet(), ones, false))
    @Test fun emptyDayIgnoresStrayCompletionIds() =
        assertNull(RecordMath.recordFor(day, emptyList(), setOf(5L), ones, false))

    @Test fun scheduledButNothingDoneStoresZeroRecord() = assertEquals(
        DayRecordEntity("2026-10-12", scheduled = 2, completed = 0, taskXp = 0, questBonus = 0),
        RecordMath.recordFor(day, listOf(occ(1), occ(2)), emptySet(), ones, false),
    )

    @Test fun halfDone() = assertEquals(
        DayRecordEntity("2026-10-12", scheduled = 2, completed = 1, taskXp = 50, questBonus = 0),
        RecordMath.recordFor(day, listOf(occ(1), occ(2)), setOf(2L), ones, false),
    )

    @Test fun completionOfUnscheduledBlockIgnored() = assertEquals(
        DayRecordEntity("2026-10-12", scheduled = 2, completed = 1, taskXp = 50, questBonus = 0),
        RecordMath.recordFor(day, listOf(occ(1), occ(2)), setOf(1L, 99L), ones, false),
    )

    @Test fun multiplierAndQuestBonus() = assertEquals(
        DayRecordEntity("2026-10-12", scheduled = 2, completed = 2, taskXp = 110, questBonus = 50),
        RecordMath.recordFor(
            day, listOf(occ(1, Category.STUDY), occ(2)), setOf(1L, 2L), ones + (Category.STUDY to 1.2), true,
        ),
    )

    @Test fun toggleTwiceGivesSameRecord() {
        val sched = listOf(occ(1), occ(2), occ(3))
        val before = RecordMath.recordFor(day, sched, setOf(1L), ones, false)
        val on = RecordMath.recordFor(day, sched, setOf(1L, 3L), ones, false)
        val off = RecordMath.recordFor(day, sched, setOf(1L), ones, false)
        assertEquals(DayRecordEntity("2026-10-12", 3, 2, 67, 0), on)
        assertEquals(before, off)
        assertEquals(DayRecordEntity("2026-10-12", 3, 1, 33, 0), off)
    }

    // --- pending weeks ---
    @Test fun mondayPendingWeekAcrossYearBoundary() = assertEquals(
        listOf(d("2025-12-29")),
        RecordMath.pendingWeeks(
            listOf(d("2025-12-30"), d("2026-01-02"), d("2026-01-06")), emptyList(), d("2026-01-06"), MONDAY,
        ),
    )

    @Test fun mondayWeekPendingOnFirstDayOfNextWeek() = assertEquals(
        listOf(d("2025-12-29")),
        RecordMath.pendingWeeks(listOf(d("2026-01-04")), emptyList(), d("2026-01-05"), MONDAY),
    )

    @Test fun mondayWeekNotPendingOnItsLastDay() = assertEquals(
        emptyList<LocalDate>(),
        RecordMath.pendingWeeks(listOf(d("2025-12-30")), emptyList(), d("2026-01-04"), MONDAY),
    )

    @Test fun sundayPendingWeeksAcrossYearBoundary() = assertEquals(
        listOf(d("2025-12-21"), d("2025-12-28")),
        RecordMath.pendingWeeks(
            listOf(d("2026-01-03"), d("2025-12-27"), d("2025-12-28"), d("2026-01-04")),
            emptyList(), d("2026-01-04"), SUNDAY,
        ),
    )

    @Test fun alreadyAwardedWeekIsSkipped() = assertEquals(
        listOf(d("2025-12-28")),
        RecordMath.pendingWeeks(
            listOf(d("2025-12-27"), d("2026-01-03")), listOf(d("2025-12-21")), d("2026-01-10"), SUNDAY,
        ),
    )

    @Test fun weekOverlappingAwardedWeekOfOtherAlignmentIsSkipped() = assertEquals(
        emptyList<LocalDate>(),
        // A Monday-aligned week 2025-12-29..2026-01-04 was already awarded; the user switched to SUNDAY.
        RecordMath.pendingWeeks(listOf(d("2026-01-03")), listOf(d("2025-12-29")), d("2026-01-10"), SUNDAY),
    )

    @Test fun noRecordsNoPendingWeeks() =
        assertEquals(emptyList<LocalDate>(), RecordMath.pendingWeeks(emptyList(), emptyList(), day, MONDAY))

    // --- most completions in one week ---
    @Test fun maxPerWeekMondayAcrossYearBoundary() = assertEquals(
        3, // 2025-12-29, 2026-01-01, 2026-01-04 share the Monday week; 2026-01-05 starts a new one
        RecordMath.maxPerWeek(
            listOf(d("2025-12-28"), d("2025-12-29"), d("2026-01-01"), d("2026-01-04"), d("2026-01-05")), MONDAY,
        ),
    )

    @Test fun maxPerWeekSundayAcrossYearBoundary() = assertEquals(
        4, // 2025-12-28..2026-01-03 (Sunday week) holds 4 of them
        RecordMath.maxPerWeek(
            listOf(d("2025-12-28"), d("2025-12-29"), d("2026-01-01"), d("2026-01-01"), d("2026-01-04")), SUNDAY,
        ),
    )

    @Test fun maxPerWeekEmptyIsZero() = assertEquals(0, RecordMath.maxPerWeek(emptyList(), MONDAY))

    // --- which blocks a date shows/schedules ---
    private fun entity(id: Long, start: Int, type: String = "DAILY", archived: Boolean = false) = BlockEntity(
        id = id, title = "e$id", startMinute = start, endMinute = start + 30, category = "WORK",
        recurrenceType = type, startDate = "2026-10-01", archived = archived,
    )

    @Test fun scheduledOnActiveOccurringBlocksSortedByStart() = assertEquals(
        listOf(2L, 1L),
        RecordMath.scheduledOn(day, day, listOf(entity(1, 600), entity(2, 300), entity(3, 100, "NONE")), emptySet())
            .map { it.block.id },
    )

    @Test fun scheduledOnPastDayKeepsArchivedBlockOnlyWhenCompleted() {
        val past = d("2026-10-05")
        val blocks = listOf(entity(1, 600), entity(2, 300, archived = true), entity(3, 400, archived = true))
        assertEquals(listOf(2L, 1L), RecordMath.scheduledOn(past, day, blocks, setOf(2L)).map { it.block.id })
        assertEquals(listOf(past, past), RecordMath.scheduledOn(past, day, blocks, setOf(2L)).map { it.date })
    }

    @Test fun scheduledOnTodayDropsArchivedEvenIfCompleted() = assertEquals(
        listOf(1L),
        RecordMath.scheduledOn(day, day, listOf(entity(1, 600), entity(2, 300, archived = true)), setOf(2L))
            .map { it.block.id },
    )
}
