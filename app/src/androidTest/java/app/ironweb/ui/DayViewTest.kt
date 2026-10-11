package app.ironweb.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.BlockItem
import app.ironweb.data.DayState
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.DayProgress
import app.ironweb.domain.Overlap
import app.ironweb.domain.Recurrence
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import app.ironweb.ui.day.DragMath
import app.ironweb.ui.day.HourHeight
import app.ironweb.ui.day.Timeline
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DayViewTest {
    @get:Rule val rule = createComposeRule()

    private val day = LocalDate.of(2026, 10, 12)

    private fun fakeDay(): DayState {
        val blocks = listOf(
            Block(1, "Morning run", 6 * 60, 6 * 60 + 45, Category.HEALTH, Recurrence.once(day)),
            Block(2, "Lecture", 7 * 60 + 30, 8 * 60 + 30, Category.STUDY, Recurrence.once(day)),
            Block(3, "Supervisor call", 8 * 60, 9 * 60, Category.WORK, Recurrence.once(day)),
        )
        val overlapping = Overlap.overlappingIds(blocks)
        val items = blocks.map { BlockItem(it, completed = false, overlapping = it.id in overlapping, links = emptyList()) }
        return DayState(day, items, DayProgress(3, 0), xp = 0, quests = emptyList())
    }

    private fun show(
        canComplete: Boolean = true,
        onToggle: (Long) -> Unit = {},
        onOpen: (Long) -> Unit = {},
    ) {
        val state = fakeDay()
        rule.setContent {
            IronwebTheme {
                Timeline(
                    items = state.items,
                    is24h = true,
                    onToggle = onToggle,
                    onOpen = onOpen,
                    onMove = { _, _, _ -> },
                    canComplete = canComplete,
                )
            }
        }
    }

    @Test fun showsAllThreeTitles() {
        show()
        listOf("Morning run", "Lecture", "Supervisor call").forEach {
            rule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test fun overlapWarningOnExactlyTheTwoConflictingPlates() {
        show()
        rule.onAllNodesWithContentDescription("Overlaps another block", useUnmergedTree = true).assertCountEquals(2)
        // Each warning sits inside one of the conflicting plates.
        rule.onNode(
            hasContentDescription("Lecture", substring = true) and
                hasContentDescription("overlaps another block", substring = true),
        ).assertExists()
        rule.onNode(
            hasContentDescription("Supervisor call", substring = true) and
                hasContentDescription("overlaps another block", substring = true),
        ).assertExists()
        rule.onNode(
            hasContentDescription("Morning run", substring = true) and
                hasContentDescription("overlaps another block", substring = true),
        ).assertDoesNotExist()
    }

    @Test fun clickingCheckInvokesOnToggleWithId() {
        val toggled = mutableListOf<Long>()
        show(onToggle = { toggled += it })
        rule.onNodeWithContentDescription("Mark Lecture done").performClick()
        assertEquals(listOf(2L), toggled)
    }

    @Test fun clickingPlateOpensIt() {
        val opened = mutableListOf<Long>()
        show(onOpen = { opened += it })
        rule.onNodeWithText("Morning run", useUnmergedTree = true).performClick()
        assertEquals(listOf(1L), opened)
    }

    @Test fun futureDayDisablesTheCheck() {
        val toggled = mutableListOf<Long>()
        show(canComplete = false, onToggle = { toggled += it })
        rule.onNodeWithContentDescription("Mark Lecture done", substring = true)
            .assertIsNotEnabled()
            .performClick()
        assertTrue(toggled.isEmpty())
        rule.onAllNodesWithContentDescription("Can't complete a future day", substring = true)
            .assertCountEquals(3)
    }

    private val moves = mutableListOf<Triple<Long, Int, Int>>()

    /** One off-grid block at 09:05–09:50 (full width, so the plate shows its range). */
    private fun showOffGrid() {
        val item = BlockItem(
            Block(7, "Focus", 9 * 60 + 5, 9 * 60 + 50, Category.WORK, Recurrence.once(day)),
            completed = false, overlapping = false, links = emptyList(),
        )
        rule.setContent {
            IronwebTheme {
                Timeline(
                    items = listOf(item),
                    is24h = true,
                    onToggle = {},
                    onOpen = {},
                    onMove = { id, s, e -> moves += Triple(id, s, e) },
                )
            }
        }
    }

    @Test fun longPressWithoutMovementOnOffGridBlockOpensMenuAndDoesNotMove() {
        showOffGrid()
        rule.onNodeWithText("Focus", useUnmergedTree = true).performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNode(hasText("Change time")).assertIsDisplayed()
        assertTrue(moves.isEmpty())
        rule.onNodeWithText("09:05–09:50", useUnmergedTree = true).assertExists()
    }

    private fun dragDown(px: Float, finish: TouchInjectionScope.() -> Unit) {
        rule.onNodeWithText("Focus", useUnmergedTree = true).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
            moveBy(Offset(0f, px / 2))
            moveBy(Offset(0f, px / 2))
            finish()
        }
        rule.waitForIdle()
    }

    @Test fun cancelledDragDoesNotMoveAndClearsPreview() {
        showOffGrid()
        dragDown(200f) { cancel() }
        assertTrue(moves.isEmpty())
        // The plate shows its own time again (no target preview).
        rule.onNodeWithText("09:05–09:50", useUnmergedTree = true).assertExists()
    }

    @Test fun releasedDragMovesExactlyOnceByWholeSteps() {
        showOffGrid()
        dragDown(200f) { up() }
        val pxPerMinute = with(rule.density) { HourHeight.toPx() } / 60f
        val expected = DragMath.snap(9 * 60 + 5, 200f, pxPerMinute, 45)
        assertTrue("expected a real move", expected.start != 9 * 60 + 5)
        assertEquals(listOf(Triple(7L, expected.start, expected.end)), moves)
        assertEquals(5, expected.start % 15) // keeps the off-grid minute offset
    }

    @Test fun longPressShowsBlockMenu() {
        show()
        rule.onNodeWithText("Morning run", useUnmergedTree = true).performTouchInput { longClick() }
        rule.waitForIdle()
        listOf("Edit", "Change time", "Duplicate", "Delete").forEach {
            rule.onNode(hasText(it)).assertIsDisplayed()
        }
    }
}
