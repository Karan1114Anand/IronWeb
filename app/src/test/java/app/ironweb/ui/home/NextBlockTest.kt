package app.ironweb.ui.home

import app.ironweb.data.BlockItem
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class NextBlockTest {
    private val day = LocalDate.of(2026, 10, 12)
    private fun item(id: Long, start: Int, end: Int, done: Boolean = false) = BlockItem(
        Block(id, "b$id", start, end, Category.WORK, Recurrence.once(day)), done, false, emptyList(),
    )

    @Test fun emptyListGivesNull() = assertNull(NextBlock.select(emptyList(), 600))

    @Test fun inProgressWinsOverUpcoming() {
        val r = NextBlock.select(listOf(item(1, 660, 720), item(2, 540, 630)), 600)!!
        assertEquals(2L, r.item.block.id)
        assertTrue(r.inProgress)
        assertEquals(30, r.minutes)
    }

    @Test fun upcomingWhenNothingInProgress() {
        val r = NextBlock.select(listOf(item(1, 720, 780), item(2, 660, 700)), 600)!!
        assertEquals(2L, r.item.block.id)
        assertFalse(r.inProgress)
        assertEquals(60, r.minutes)
    }

    @Test fun skipsCompletedInProgress() {
        val r = NextBlock.select(listOf(item(1, 540, 630, done = true), item(2, 700, 720)), 600)!!
        assertEquals(2L, r.item.block.id)
        assertFalse(r.inProgress)
    }

    @Test fun skipsCompletedUpcoming() =
        assertNull(NextBlock.select(listOf(item(1, 700, 720, done = true)), 600))

    @Test fun pastBlocksAreIgnored() =
        assertNull(NextBlock.select(listOf(item(1, 480, 540)), 600))

    @Test fun exactStartIsInProgress() {
        val r = NextBlock.select(listOf(item(1, 600, 660)), 600)!!
        assertTrue(r.inProgress)
        assertEquals(60, r.minutes)
    }

    @Test fun exactEndIsOver() =
        assertNull(NextBlock.select(listOf(item(1, 540, 600)), 600))

    @Test fun lastMinuteIsStillInProgress() {
        val r = NextBlock.select(listOf(item(1, 540, 600)), 599)!!
        assertTrue(r.inProgress)
        assertEquals(1, r.minutes)
    }

    @Test fun earliestStartAmongInProgress() {
        val r = NextBlock.select(listOf(item(1, 590, 700), item(2, 560, 720)), 600)!!
        assertEquals(2L, r.item.block.id)
    }
}
