package app.ironweb.domain
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ModelsTest {
    private val date = LocalDate.of(2026, 10, 12)
    private fun block(start: Int, end: Int) =
        Block(1L, "t", start, end, Category.STUDY, Recurrence.once(date))

    @Test fun equalStartEndRejected() { assertThrows(IllegalArgumentException::class.java) { block(600, 600) } }
    @Test fun negativeStartRejected() { assertThrows(IllegalArgumentException::class.java) { block(-1, 60) } }
    @Test fun endPastDayRejected() { assertThrows(IllegalArgumentException::class.java) { block(0, 1441) } }
    @Test fun fullDayAccepted() { val b = block(0, 1440); assertEquals(1440, b.durationMinutes) }
    @Test fun durationIsEndMinusStart() = assertEquals(90, block(540, 630).durationMinutes)
    @Test fun onceUsesNoneRecurrence() = assertEquals(RecurrenceType.NONE, Recurrence.once(date).type)
}
