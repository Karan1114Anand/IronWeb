package app.ironweb.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.domain.BadgeKey
import app.ironweb.domain.Levels
import app.ironweb.ui.progress.BadgeGrid
import app.ironweb.ui.progress.ProgressContent
import app.ironweb.ui.progress.ProgressState
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ProgressUiTest {
    @get:Rule val rule = createComposeRule()

    private val unlocked = mapOf(BadgeKey.FIRST_BLOCK to LocalDate.of(2026, 10, 12))

    @Test fun badgeGridDescribesEarnedAndLocked() {
        rule.setContent { IronwebTheme { BadgeGrid(unlocked, Locale.UK) } }
        rule.onNodeWithContentDescription("First block badge. Unlocked 12 Oct 2026").assertIsDisplayed()
        rule.onNodeWithContentDescription("Seven-day streak badge, locked. Reach a 7-day streak").assertIsDisplayed()
        rule.onNodeWithContentDescription("Thirty-block week badge, locked. Complete 30 blocks in one week").assertIsDisplayed()
        rule.onNodeWithContentDescription("Ten videos badge, locked. Finish 10 videos").assertIsDisplayed()
    }

    @Test fun lockedBadgesShowLockedAndHintText() {
        rule.setContent { IronwebTheme { BadgeGrid(unlocked, Locale.UK) } }
        rule.onNodeWithText("Unlocked 12 Oct 2026", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Finish 10 videos", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(3, rule.onAllLocked())
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllLocked() =
        onAllNodesWithText("Locked", useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun headerShowsTitleXpToNextAndStats() {
        val state = ProgressState(Levels.info(150), 150, 3, 5, 0.6, emptyList(), unlocked)
        rule.setContent { IronwebTheme { ProgressContent(state, PaddingValues()) } }
        rule.onNodeWithText("Apprentice").assertIsDisplayed()
        rule.onNodeWithText("233 XP to Journeyman").assertIsDisplayed()
        rule.onNodeWithText("150").assertIsDisplayed()
        rule.onNodeWithText("3 days").assertIsDisplayed()
        rule.onNodeWithText("5 days").assertIsDisplayed()
        rule.onNodeWithText("60%").assertIsDisplayed()
    }

    @Test fun zeroStateInvitesToAct() {
        var opened = 0
        val state = ProgressState(Levels.info(0), 0, 0, 0, 0.0, emptyList(), emptyMap())
        rule.setContent { IronwebTheme { ProgressContent(state, PaddingValues(), onOpenToday = { opened++ }) } }
        rule.onNodeWithText("No streak yet").assertIsDisplayed()
        rule.onNodeWithText("Go to today").performScrollTo().performClick()
        assertEquals(1, opened)
    }
}
