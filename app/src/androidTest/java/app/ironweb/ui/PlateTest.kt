package app.ironweb.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.BlockItem
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.ui.components.Plate
import app.ironweb.ui.components.TemperBar
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PlateTest {
    @get:Rule val rule = createComposeRule()

    private fun item(done: Boolean = false, overlapping: Boolean = false) = BlockItem(
        Block(1, "Linear algebra", 14 * 60 + 5, 15 * 60 + 30, Category.STUDY, Recurrence.once(LocalDate.of(2026, 10, 12))),
        done, overlapping, emptyList(),
    )

    @Test fun showsTitleAndTime24h() {
        rule.setContent { IronwebTheme { Plate(item(), is24h = true, onToggle = {}, onClick = {}) } }
        rule.onNodeWithText("Linear algebra", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("14:05–15:30", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Study, 1 h 25 min", useUnmergedTree = true).assertExists()
    }

    @Test fun showsTime12h() {
        rule.setContent { IronwebTheme { Plate(item(), is24h = false, onToggle = {}, onClick = {}) } }
        rule.onNodeWithText("2:05 PM–3:30 PM", useUnmergedTree = true).assertExists()
    }

    @Test fun toggleFiresAndReflectsState() {
        var toggles = 0
        var done by mutableStateOf(false)
        rule.setContent {
            IronwebTheme { Plate(item(done = done), is24h = true, onToggle = { toggles++; done = !done }, onClick = {}) }
        }
        val check = rule.onNodeWithContentDescription("Mark Linear algebra done")
        check.assertIsOff()
        check.performClick()
        assertEquals(1, toggles)
        check.assertIsOn()
    }

    @Test fun checkTouchTargetIsAtLeast48dp() {
        rule.setContent { IronwebTheme { Plate(item(), is24h = true, onToggle = {}, onClick = {}) } }
        rule.onNodeWithContentDescription("Mark Linear algebra done")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test fun clickOpensBlock() {
        var clicks = 0
        rule.setContent { IronwebTheme { Plate(item(), is24h = true, onToggle = {}, onClick = { clicks++ }) } }
        rule.onNodeWithText("Linear algebra", substring = true, useUnmergedTree = true).performClick()
        assertEquals(1, clicks)
    }

    @Test fun overlapWarningHasContentDescription() {
        rule.setContent { IronwebTheme { Plate(item(overlapping = true), is24h = true, onToggle = {}, onClick = {}) } }
        rule.onNodeWithContentDescription("Overlaps another block", useUnmergedTree = true).assertExists()
    }

    @Test fun noOverlapWarningWhenNotOverlapping() {
        rule.setContent { IronwebTheme { Plate(item(), is24h = true, onToggle = {}, onClick = {}) } }
        rule.onNodeWithContentDescription("Overlaps another block", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun temperBarExposesProgress() {
        rule.setContent { IronwebTheme { TemperBar(0.4f) } }
        rule.onNode(SemanticsMatcher("progress 0.4") {
            it.config.getOrElseNullable(SemanticsProperties.ProgressBarRangeInfo) { null }?.current == 0.4f
        }).assertExists()
    }
}
