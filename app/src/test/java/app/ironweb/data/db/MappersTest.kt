package app.ironweb.data.db

import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {
    private val full = Block(
        id = 7, title = "Deep work", startMinute = 540, endMinute = 600,
        category = Category.WORK,
        recurrence = Recurrence(RecurrenceType.WEEKLY, LocalDate.of(2026, 10, 12), LocalDate.of(2027, 1, 31)),
        notes = "Chapter 4", reminderLeadMinutes = 15,
    )

    @Test fun roundTripsEveryField() {
        assertEquals(full, full.toEntity().toDomain())
    }

    @Test fun entityStoresStringsAndIsoDates() {
        val e = full.toEntity()
        assertEquals(7L, e.id)
        assertEquals("WORK", e.category)
        assertEquals("WEEKLY", e.recurrenceType)
        assertEquals("2026-10-12", e.startDate)
        assertEquals("2027-01-31", e.endDate)
        assertEquals(15, e.reminderLeadMinutes)
        assertEquals("Chapter 4", e.notes)
        assertEquals(false, e.archived)
    }

    @Test fun nullablesRoundTrip() {
        val b = Block(0, "Run", 360, 390, Category.HEALTH, Recurrence.once(LocalDate.of(2026, 1, 2)))
        val e = b.toEntity()
        assertNull(e.endDate)
        assertNull(e.reminderLeadMinutes)
        assertEquals(b, e.toDomain())
    }

    @Test fun allCategoriesAndRecurrenceTypesRoundTrip() {
        for (c in Category.values()) for (r in RecurrenceType.values()) {
            val b = Block(1, "x", 0, 10, c, Recurrence(r, LocalDate.of(2026, 3, 4)))
            assertEquals(b, b.toEntity().toDomain())
        }
    }
}
