package app.ironweb.ui.day

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.ui.editor.EditorTags
import app.ironweb.ui.editor.EditorViewModel
import app.ironweb.ui.theme.IronwebTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class EditorPaneTest {
    @get:Rule val rule = createComposeRule()

    private val day = LocalDate.of(2026, 10, 12)
    private lateinit var db: IronwebDatabase
    private lateinit var repo: Repository
    private var blockId = 0L

    @Before fun setUp() {
        db = IronwebDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
        repo = Repository(db, MutableStateFlow(Settings()), clock = { day }, onChanged = {})
        blockId = runBlocking {
            repo.saveBlock(Block(0, "Morning run", 420, 465, Category.HEALTH, Recurrence.once(day)), emptyList())
        }
    }

    @After fun tearDown() { db.close() }

    @Test fun reopeningTheSameBlockAfterSaveShowsSavedValuesAndStaysOpen() {
        var target by mutableStateOf<PaneTarget?>(null)
        var opens = 0
        var created = 0
        var closes = 0
        rule.setContent {
            IronwebTheme {
                EditorPane(
                    target = target,
                    newEditor = { t -> created++; EditorViewModel(repo, MutableStateFlow(Settings()), t.blockId, day, t.start) },
                    onClose = { closes++; target = null },
                    onAdd = {},
                )
            }
        }
        target = PaneTarget(blockId, null, ++opens)
        rule.waitUntil(5_000) { rule.onAllNodesWithTagExists(EditorTags.TITLE) }
        rule.onNodeWithTag(EditorTags.TITLE).performTextClearance()
        rule.onNodeWithTag(EditorTags.TITLE).performTextInput("Evening run")
        rule.onNode(hasText("Save") and hasClickAction()).performClick()
        rule.waitUntil(5_000) { closes == 1 }
        assertEquals("Evening run", runBlocking { repo.observeDay(day).first().items.single().block.title })

        // Same block again: a fresh editor with the saved title, and it stays open.
        target = PaneTarget(blockId, null, ++opens)
        rule.waitUntil(5_000) { rule.onAllNodesWithTagExists(EditorTags.TITLE) }
        rule.onNodeWithText("Evening run").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(1, closes)
        assertEquals("every open builds a fresh editor", 2, created)
        rule.onNodeWithTag(EditorTags.TITLE).assertIsDisplayed()
    }

    @Test fun reopeningAfterCancelDoesNotShowTheOldUnsavedForm() {
        var target by mutableStateOf<PaneTarget?>(null)
        var opens = 0
        var created = 0
        rule.setContent {
            IronwebTheme {
                EditorPane(
                    target = target,
                    newEditor = { t -> created++; EditorViewModel(repo, MutableStateFlow(Settings()), t.blockId, day, t.start) },
                    onClose = { target = null },
                    onAdd = {},
                )
            }
        }
        target = PaneTarget(blockId, null, ++opens)
        rule.waitUntil(5_000) { rule.onAllNodesWithTagExists(EditorTags.TITLE) }
        rule.onNodeWithTag(EditorTags.TITLE).performTextInput(" draft")
        rule.onNodeWithText("Discard changes?").assertDoesNotExist()
        target = null // pane closed (e.g. by selecting nothing)
        rule.waitForIdle()
        target = PaneTarget(blockId, null, ++opens)
        rule.waitUntil(5_000) { rule.onAllNodesWithTagExists(EditorTags.TITLE) }
        rule.onNodeWithText("Morning run").assertIsDisplayed()
        assertEquals("every open builds a fresh editor", 2, created)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagExists(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
}
