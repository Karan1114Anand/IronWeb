package app.ironweb.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.ui.editor.EditorContent
import app.ironweb.ui.editor.EditorForm
import app.ironweb.ui.editor.EditorTags
import app.ironweb.ui.editor.EditorValidation
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class EditorTest {
    @get:Rule val rule = createComposeRule()

    private val day = LocalDate.of(2026, 10, 12)

    private fun show(initial: EditorForm, others: List<Block> = emptyList()) {
        rule.setContent {
            var form by mutableStateOf(initial)
            IronwebTheme {
                EditorContent(
                    form = form,
                    onChange = { form = it },
                    isNew = true,
                    is24h = true,
                    defaultLead = 10,
                    repeatStart = day,
                    others = others,
                    onSave = {},
                    onCancel = {},
                    onDelete = null,
                )
            }
        }
    }

    private fun save() = rule.onNode(hasText("Save") and hasClickAction())

    @Test fun validInputEnablesSave() {
        show(EditorForm.new(420).copy(title = "Morning run"))
        save().assertIsEnabled()
    }

    @Test fun blankTitleShowsErrorAndDisablesSave() {
        show(EditorForm.new(420).copy(title = "Run"))
        rule.onNodeWithTag(EditorTags.TITLE).performTextClearance()
        rule.onNodeWithText(EditorValidation.TITLE_BLANK, useUnmergedTree = true).assertIsDisplayed()
        save().assertIsNotEnabled()
        rule.onNodeWithTag(EditorTags.TITLE).performTextInput("Run again")
        save().assertIsEnabled()
    }

    @Test fun endBeforeStartShowsErrorAndDisablesSave() {
        show(EditorForm.new(420).copy(title = "Run", start = 480, end = 420))
        rule.onNodeWithText(EditorValidation.END_NOT_AFTER_START, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        save().assertIsNotEnabled()
    }

    @Test fun overlapIsAWarningNotAnError() {
        val other = Block(9, "Morning run", 420, 465, Category.HEALTH, Recurrence.once(day))
        show(EditorForm.new(420).copy(title = "Stretch", start = 450, end = 480), others = listOf(other))
        rule.onNodeWithText("Overlaps Morning run, 07:00–07:45", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        save().assertIsEnabled()
    }
}
