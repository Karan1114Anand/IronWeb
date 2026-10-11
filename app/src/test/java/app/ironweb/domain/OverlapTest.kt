package app.ironweb.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlapTest {
    private fun b(id: Long, s: Int, e: Int) =
        Block(id, "t$id", s, e, Category.WORK, Recurrence.once(LocalDate.of(2026, 1, 5)))

    @Test fun backToBackIsNotOverlap() = assertFalse(Overlap.overlaps(b(1, 540, 600), b(2, 600, 660)))
    @Test fun partialOverlap() = assertTrue(Overlap.overlaps(b(1, 540, 630), b(2, 600, 660)))
    @Test fun containment() = assertTrue(Overlap.overlaps(b(1, 540, 720), b(2, 600, 660)))
    @Test fun identical() = assertTrue(Overlap.overlaps(b(1, 540, 600), b(2, 540, 600)))

    @Test fun idsFlagsOnlyConflicting() =
        assertEquals(
            setOf(1L, 2L),
            Overlap.overlappingIds(listOf(b(1, 540, 630), b(2, 600, 660), b(3, 700, 760))),
        )

    @Test fun emptyAndSingle() {
        assertEquals(emptySet<Long>(), Overlap.overlappingIds(emptyList()))
        assertEquals(emptySet<Long>(), Overlap.overlappingIds(listOf(b(1, 0, 60))))
    }
}
