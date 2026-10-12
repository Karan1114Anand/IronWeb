package app.ironweb.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FireTimeTest {
    private val ny = ZoneId.of("America/New_York")

    @Test fun normalDay() {
        val t = ReminderScheduler.fireTime(LocalDate.of(2026, 10, 12), 9 * 60, 10, ny)
        assertEquals(ZonedDateTime.of(2026, 10, 12, 8, 50, 0, 0, ny).toInstant(), t)
    }

    @Test fun leadLongerThanStartCrossesToPreviousDay() {
        val t = ReminderScheduler.fireTime(LocalDate.of(2026, 10, 12), 5, 30, ny)
        assertEquals(ZonedDateTime.of(2026, 10, 11, 23, 35, 0, 0, ny).toInstant(), t)
    }

    @Test fun springForwardGapShiftsForward() {
        val t = ReminderScheduler.fireTime(LocalDate.of(2026, 3, 8), 2 * 60 + 40, 10, ny)
        // 02:30 does not exist; atZone shifts it to 03:30 EDT
        assertEquals(ZonedDateTime.of(2026, 3, 8, 3, 30, 0, 0, ny).toInstant(), t)
    }

    @Test fun fallBackOverlapFiresOnceAtEarlierOffset() {
        val t = ReminderScheduler.fireTime(LocalDate.of(2026, 11, 1), 1 * 60 + 40, 10, ny)
        val earlier = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, ny).withEarlierOffsetAtOverlap().toInstant()
        assertEquals(earlier, t)
    }

    @Test fun zoneChangeGivesDifferentInstant() {
        val d = LocalDate.of(2026, 10, 12)
        assertNotEquals(
            ReminderScheduler.fireTime(d, 600, 10, ny),
            ReminderScheduler.fireTime(d, 600, 10, ZoneId.of("Asia/Kolkata")),
        )
    }
}
