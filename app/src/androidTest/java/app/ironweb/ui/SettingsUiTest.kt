package app.ironweb.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.Settings
import app.ironweb.domain.Category
import app.ironweb.ui.settings.AboutInfo
import app.ironweb.ui.settings.BackupDialog
import app.ironweb.ui.settings.BackupDialogs
import app.ironweb.ui.settings.SettingsActions
import app.ironweb.ui.settings.SettingsContent
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
class SettingsUiTest {
    @get:Rule val rule = createComposeRule()

    private val about = AboutInfo("1.0.0", 1)

    private fun show(s: Settings = Settings(), actions: SettingsActions = SettingsActions()) =
        rule.setContent { IronwebTheme { SettingsContent(s, about, PaddingValues(), actions) } }

    @Test fun switchesReflectStateAndInvokeCallbacks() {
        var sound: Boolean? = null
        var haptics: Boolean? = null
        show(actions = SettingsActions(onSound = { sound = it }, onHaptics = { haptics = it }))
        rule.onNodeWithText("Sound").performScrollTo().assertIsOff().performClick()
        rule.onNodeWithText("Haptics").performScrollTo().assertIsOn().performClick()
        assertEquals(true, sound)
        assertEquals(false, haptics)
    }

    @Test fun weekStartShowsSelectionAndReports() {
        var picked: DayOfWeek? = null
        show(Settings(weekStart = DayOfWeek.SUNDAY), SettingsActions(onWeekStart = { picked = it }))
        rule.onNode(hasText("Sunday")).assertIsSelected()
        rule.onNode(hasText("Monday")).assertIsNotSelected()
        rule.onNode(hasText("Saturday")).performClick()
        assertEquals(DayOfWeek.SATURDAY, picked)
    }

    @Test fun timeFormatToggleReports() {
        var use24: Boolean? = null
        show(Settings(use24h = true), SettingsActions(onUse24h = { use24 = it }))
        rule.onNode(hasText("24-hour")).assertIsSelected()
        rule.onNode(hasText("12-hour")).performClick()
        assertEquals(false, use24)
    }

    @Test fun summaryTimeHonorsClockFormat() {
        show(Settings(use24h = false, summaryMinute = 8 * 60, streakCheckMinute = 20 * 60))
        rule.onNodeWithText("8:00 AM").performScrollTo().assertExists()
        rule.onNodeWithText("8:00 PM").performScrollTo().assertExists()
    }

    @Test fun summaryTimeIn24h() {
        show(Settings(use24h = true))
        rule.onNodeWithText("08:00").performScrollTo().assertExists()
        rule.onNodeWithText("20:00").performScrollTo().assertExists()
    }

    @Test fun multiplierSliderShowsValueAndHasSemantics() {
        show(Settings(multipliers = Category.entries.associateWith { 1.0 } + (Category.STUDY to 1.5)))
        rule.onNodeWithTag("mult-value-STUDY").performScrollTo().assertTextEquals("1.5x")
        rule.onNodeWithTag("mult-STUDY").performScrollTo()
            .assert(SemanticsMatcher("state description") {
                (it.config.getOrNull(SemanticsProperties.StateDescription)) == "Study XP multiplier 1.5x"
            })
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Higher values make that category worth more XP.").performScrollTo().assertExists()
    }

    @Test fun bonusSliderShowsDefault() {
        show()
        rule.onNodeWithTag("bonus-value").performScrollTo().assertTextEquals("70 XP")
    }

    @Test fun exportAndImportButtonsInvoke() {
        var export = 0
        var import = 0
        show(actions = SettingsActions(onExport = { export++ }, onImport = { import++ }))
        rule.onNodeWithText("Export backup").performScrollTo().performClick()
        rule.onNodeWithText("Import backup").performScrollTo().performClick()
        assertEquals(1, export)
        assertEquals(1, import)
    }

    @Test fun aboutShowsVersionAndPrivacyLine() {
        show()
        rule.onNodeWithText("Ironweb 1.0.0 (1)").performScrollTo().assertExists()
        rule.onNodeWithText("Data stays on your device").performScrollTo().assertExists()
    }

    @Test fun confirmDialogAsksBeforeReplacing() {
        var confirmed = 0
        var dismissed = 0
        rule.setContent {
            IronwebTheme { BackupDialogs(BackupDialog.ConfirmImport("{}"), { confirmed++ }, { dismissed++ }) }
        }
        rule.onNodeWithText("Replace all current data?").assertExists()
        rule.onNodeWithText("This can't be undone.").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissed)
        assertEquals(0, confirmed)
        rule.onNodeWithText("Replace").performClick()
        assertEquals(1, confirmed)
    }

    @Test fun errorDialogShowsReadableText() {
        rule.setContent {
            IronwebTheme { BackupDialogs(BackupDialog.Error("Import failed", "Not a valid Ironweb backup: malformed JSON"), {}, {}) }
        }
        rule.onNodeWithText("Not a valid Ironweb backup: malformed JSON").assertExists()
        rule.onNodeWithText("Your data is unchanged.").assertExists()
    }

    @Test fun multiplierSemanticSetProgressCommitsTheNewValue() {
        val committed = mutableListOf<Pair<Category, Double>>()
        show(actions = SettingsActions(onMultiplier = { c, v -> committed += c to v }))
        rule.onNodeWithTag("mult-STUDY").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.2f) }
        rule.waitForIdle()
        assertEquals(listOf(Category.STUDY to 1.2), committed)
        rule.onNodeWithTag("mult-STUDY")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.7f) }
        rule.waitForIdle()
        assertEquals(Category.STUDY to 1.7, committed.last())
    }

    @Test fun bonusSemanticSetProgressCommitsTheNewValue() {
        val committed = mutableListOf<Int>()
        show(actions = SettingsActions(onWeeklyBonusMax = { committed += it }))
        rule.onNodeWithTag("bonus").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(90f) }
        rule.waitForIdle()
        assertEquals(listOf(90), committed)
    }

    @Test fun multiplierKeyboardStepCommitsTheNewValue() {
        val committed = mutableListOf<Double>()
        show(actions = SettingsActions(onMultiplier = { _, v -> committed += v }))
        rule.onNodeWithTag("mult-STUDY").performScrollTo().requestFocus()
        rule.onNodeWithTag("mult-STUDY").performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        assertEquals(listOf(1.1), committed)
    }
}
