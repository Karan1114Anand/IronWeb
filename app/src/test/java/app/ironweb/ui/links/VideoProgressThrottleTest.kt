package app.ironweb.ui.links

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoProgressThrottleTest {
    private var now = 0L
    private val emitted = mutableListOf<Pair<Int, Int>>()
    private val t = VideoProgressThrottle(intervalMs = 5000, clock = { now }) { p, d -> emitted += p to d }

    @Test fun firstReportEmitsImmediately() {
        t.report(1, 100)
        assertEquals(listOf(1 to 100), emitted)
    }

    @Test fun reportsWithinIntervalAreHeld() {
        t.report(1, 100)
        now = 1000; t.report(2, 100)
        now = 4999; t.report(6, 100)
        assertEquals(listOf(1 to 100), emitted)
        now = 5000; t.report(7, 100)
        assertEquals(listOf(1 to 100, 7 to 100), emitted)
    }

    @Test fun flushEmitsPendingOnce() {
        t.report(1, 100)
        now = 2000; t.report(3, 100)
        t.flush()
        t.flush()
        assertEquals(listOf(1 to 100, 3 to 100), emitted)
    }

    @Test fun flushWithNothingPendingDoesNothing() {
        t.flush()
        assertEquals(emptyList<Pair<Int, Int>>(), emitted)
        t.report(1, 100)
        t.flush()
        assertEquals(listOf(1 to 100), emitted)
    }

    @Test fun durationUpdatesWithoutPosition() {
        t.updateDuration(300)
        assertEquals(300, t.lastDuration)
        assertEquals(emptyList<Pair<Int, Int>>(), emitted)
        t.report(10)
        assertEquals(listOf(10 to 300), emitted)
    }

    @Test fun samePositionNotRepeated() {
        t.report(5, 100)
        now = 6000; t.report(5, 100)
        assertEquals(listOf(5 to 100), emitted)
    }
}
