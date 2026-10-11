package app.ironweb.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.BlockItem
import app.ironweb.data.DayState
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.DayProgress
import app.ironweb.domain.Recurrence
import app.ironweb.ui.month.MonthContent
import app.ironweb.ui.month.MonthUiState
import app.ironweb.ui.theme.IronwebTheme
import app.ironweb.ui.week.WeekContent
import app.ironweb.ui.week.WeekUiState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class WeekMonthTest {
    @get:Rule val rule = createComposeRule()

    private val today = LocalDate.of(2027, 3, 10)

    private fun item(id: Long, title: String, start: Int, end: Int, day: LocalDate, done: Boolean = false) =
        BlockItem(Block(id, title, start, end, Category.STUDY, Recurrence.once(day)), done, false, emptyList())

    private fun day(d: LocalDate, scheduled: Int, completed: Int, items: List<BlockItem> = emptyList()) =
        DayState(d, items, DayProgress(scheduled, completed), 0, emptyList())

    @Test fun monthShowsIndicatorSemanticsAndSundayHeaderOrder() {
        val month = YearMonth.of(2027, 3)
        val days = listOf(
            day(LocalDate.of(2027, 3, 2), 0, 0),
            day(LocalDate.of(2027, 3, 3), 5, 3),
            day(LocalDate.of(2027, 3, 4), 4, 4),
            day(LocalDate.of(2027, 3, 5), 2, 0),
        )
        val state = MonthUiState.from(month, days, today, DayOfWeek.SUNDAY)
        var opened = -1L
        rule.setContent {
            IronwebTheme {
                MonthContent(state, PaddingValues(), {}, {}, {}, onOpenDay = { opened = it })
            }
        }
        rule.onNodeWithContentDescription("2 March: no blocks").assertIsDisplayed()
        rule.onNodeWithContentDescription("3 March: 3 of 5 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("4 March: 4 of 4 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("5 March: 0 of 2 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("10 March: no blocks, today").assertIsDisplayed()
        rule.onNodeWithText("7 of 11 blocks done").assertIsDisplayed()

        // Weekday header follows Settings.weekStart: Sunday first.
        val tops = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").map {
            rule.onNodeWithText(it).fetchSemanticsNode().positionInRoot.x
        }
        assertEquals(tops.sorted(), tops)

        rule.onNodeWithContentDescription("3 March: 3 of 5 done").performClick()
        assertEquals(LocalDate.of(2027, 3, 3).toEpochDay(), opened)
    }

    @Test fun weekShowsPlannedHoursAndAverageWithEmptyDayExcluded() {
        val mon = LocalDate.of(2027, 3, 8)
        val days = listOf(
            day(mon, 4, 4, listOf(item(1, "Lecture", 540, 690, mon, true))),       // 2.5 h, 100%
            day(mon.plusDays(1), 4, 2, listOf(item(2, "Gym", 1020, 1110, mon.plusDays(1)))), // 1.5 h, 50%
            day(mon.plusDays(2), 0, 0),                                              // empty: excluded
            day(mon.plusDays(3), 1, 0, listOf(item(3, "Reading", 600, 720, mon.plusDays(3)))), // 2.0 h, 0%
            day(mon.plusDays(4), 0, 0),
            day(mon.plusDays(5), 0, 0),
            day(mon.plusDays(6), 0, 0),
        )
        val state = WeekUiState.from(days, today, is24h = true)
        var opened = -1L
        rule.setContent {
            IronwebTheme {
                WeekContent(state, PaddingValues(), {}, {}, {}, onOpenDay = { opened = it })
            }
        }
        // (100 + 50 + 0) / 3 = 50%; counting the empty days would give 21%.
        rule.onNodeWithContentDescription("Weekly average 50 percent").assertIsDisplayed()
        rule.onNodeWithText("50%").assertIsDisplayed()
        rule.onNodeWithText("2.5 h").assertIsDisplayed()
        rule.onNodeWithText("1.5 h").assertIsDisplayed()
        rule.onNodeWithText("2.0 h").assertIsDisplayed()
        rule.onNodeWithContentDescription("Monday 8 March: 2.5 h planned, 4 of 4 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("Wednesday 10 March, today: 0.0 h planned, no blocks").assertIsDisplayed()
        rule.onNodeWithText("Lecture").performClick()
        assertEquals(mon.toEpochDay(), opened)
    }

    @Test fun monthCellsAreAtLeast48dpWideAt360dp() {
        val state = MonthUiState.from(YearMonth.of(2027, 3), emptyList(), today, DayOfWeek.MONDAY)
        rule.setContent {
            IronwebTheme {
                androidx.compose.foundation.layout.Box(Modifier.width(360.dp)) {
                    MonthContent(state, PaddingValues(), {}, {}, {}, {})
                }
            }
        }
        rule.onNodeWithContentDescription("3 March: no blocks")
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test fun longTitlesWrapFullyAndBusyDayChipsAreReachable() {
        val mon = LocalDate.of(2027, 3, 8)
        val long = "Write thesis chapter on load paths in welded joints and review supervisor comments"
        val items = (1L..12L).map { item(it, if (it == 12L) long else "Block ${'A' + it.toInt()}", 360 + it.toInt() * 30, 380 + it.toInt() * 30, mon) }
        val days = List(7) { i -> if (i == 0) day(mon, 12, 0, items) else day(mon.plusDays(i.toLong()), 0, 0) }
        val state = WeekUiState.from(days, today, is24h = true)
        rule.setContent {
            IronwebTheme {
                androidx.compose.foundation.layout.Box(Modifier.size(360.dp, 500.dp)) {
                    WeekContent(state, PaddingValues(), {}, {}, {}, {})
                }
            }
        }
        fun reach(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
            repeat(20) {
                if (runCatching { node.assertIsDisplayed() }.isSuccess) return
                rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 200f) }
            }
            node.assertIsDisplayed()
        }
        items.forEach { reach(rule.onNodeWithContentDescription(it.block.title, substring = true)) }
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        rule.onNodeWithText(long, useUnmergedTree = true).also(::reach).fetchSemanticsNode().config
            .getOrNull(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        assertTrue("title is clipped", results.isNotEmpty() && results.none { it.hasVisualOverflow })
    }
}
