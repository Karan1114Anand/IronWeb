package app.ironweb.ui.day

import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OverlapLayoutTest {
    private val day = LocalDate.of(2026, 10, 12)
    private fun b(id: Long, s: Int, e: Int) = Block(id, "B$id", s, e, Category.WORK, Recurrence.once(day))

    @Test fun empty() = assertEquals(emptyMap<Long, ColumnSlot>(), OverlapLayout.columns(emptyList()))

    @Test fun noOverlapEachFullWidth() = assertEquals(
        mapOf(1L to ColumnSlot(0, 1), 2L to ColumnSlot(0, 1), 3L to ColumnSlot(0, 1)),
        OverlapLayout.columns(listOf(b(1, 420, 465), b(2, 465, 540), b(3, 600, 660))),
    )

    @Test fun twoOverlappingSideBySide() = assertEquals(
        mapOf(1L to ColumnSlot(0, 2), 2L to ColumnSlot(1, 2)),
        OverlapLayout.columns(listOf(b(2, 600, 700), b(1, 540, 630))),
    )

    @Test fun chainReusesFreeColumn() = assertEquals(
        // A-B overlap, B-C overlap, A and C do not: C takes A's column, the group has two columns.
        mapOf(1L to ColumnSlot(0, 2), 2L to ColumnSlot(1, 2), 3L to ColumnSlot(0, 2)),
        OverlapLayout.columns(listOf(b(1, 540, 600), b(2, 570, 660), b(3, 600, 690))),
    )

    @Test fun identicalTimes() = assertEquals(
        mapOf(1L to ColumnSlot(0, 2), 2L to ColumnSlot(1, 2)),
        OverlapLayout.columns(listOf(b(1, 540, 600), b(2, 540, 600))),
    )

    @Test fun groupsAreIndependent() = assertEquals(
        mapOf(
            1L to ColumnSlot(0, 3), 2L to ColumnSlot(1, 3), 3L to ColumnSlot(2, 3),
            4L to ColumnSlot(0, 1),
        ),
        OverlapLayout.columns(listOf(b(1, 540, 600), b(2, 545, 600), b(3, 550, 600), b(4, 700, 720))),
    )
}
