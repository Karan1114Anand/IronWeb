package app.ironweb.ui.day

import org.junit.Assert.assertEquals
import org.junit.Test

class DragMathTest {
    // 2 px per minute: 30 px = 15 minutes.
    private val ppm = 2f

    @Test fun noMovementKeepsTime() =
        assertEquals(MoveTarget(420, 465), DragMath.snap(420, 0f, ppm, 45))

    @Test fun snapsDownWhenBelowHalfStep() =
        assertEquals(MoveTarget(420, 465), DragMath.snap(420, 14f, ppm, 45)) // 7 min

    @Test fun snapsUpAtHalfStep() =
        assertEquals(MoveTarget(435, 480), DragMath.snap(420, 16f, ppm, 45)) // 8 min

    @Test fun movesBackwards() =
        assertEquals(MoveTarget(360, 405), DragMath.snap(420, -120f, ppm, 45)) // -60 min

    // The delta snaps, not the absolute start: an off-grid block keeps its minute offset.
    @Test fun offGridUnmovedStaysPut() =
        assertEquals(MoveTarget(545, 595), DragMath.snap(545, 0f, ppm, 50))

    @Test fun offGridSmallMoveStaysPut() =
        assertEquals(MoveTarget(430, 475), DragMath.snap(430, 12f, ppm, 45)) // 6 min

    @Test fun offGridMovesByWholeSteps() =
        assertEquals(MoveTarget(560, 610), DragMath.snap(545, 30f, ppm, 50)) // +15 min

    @Test fun offGridMovesBackByWholeSteps() =
        assertEquals(MoveTarget(400, 445), DragMath.snap(430, -64f, ppm, 45)) // -32 min -> -30

    @Test fun offGridClampsAtStartOfDay() =
        assertEquals(MoveTarget(0, 45), DragMath.snap(10, -100f, ppm, 45))

    @Test fun keepsDuration() {
        val t = DragMath.snap(600, 95f, ppm, 70)
        assertEquals(70, t.end - t.start)
        assertEquals(0, (t.start - 600) % 15)
    }

    @Test fun clampsAtStartOfDay() =
        assertEquals(MoveTarget(0, 45), DragMath.snap(60, -1000f, ppm, 45))

    @Test fun clampsAtEndOfDay() =
        assertEquals(MoveTarget(1395, 1440), DragMath.snap(1300, 1000f, ppm, 45))

    @Test fun clampKeepsOffGridDurationInsideDay() =
        assertEquals(MoveTarget(1390, 1440), DragMath.snap(1300, 1000f, ppm, 50))

    @Test fun zeroPxPerMinuteDoesNotMove() =
        assertEquals(MoveTarget(420, 465), DragMath.snap(420, 50f, 0f, 45))
}
