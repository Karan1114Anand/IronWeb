package app.ironweb.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.BlockItem
import app.ironweb.data.db.LinkEntity
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.domain.YouTubeRef
import app.ironweb.ui.components.Plate
import app.ironweb.ui.links.LINK_PREVIEW_TAG
import app.ironweb.ui.links.LinkCard
import app.ironweb.ui.links.LinkPreviewLine
import app.ironweb.ui.links.LinkTags
import app.ironweb.ui.links.NOTE_DEBOUNCE_MS
import app.ironweb.ui.links.PlaceholderReason
import app.ironweb.ui.links.UNPLAYABLE_TEXT
import app.ironweb.ui.links.VideoPlaceholder
import app.ironweb.ui.theme.IronwebTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class LinksUiTest {
    @get:Rule val rule = createComposeRule()

    private val yt = LinkEntity(id = 1, blockId = 1, url = "https://youtu.be/dQw4w9WgXcQ", type = "YOUTUBE", title = "")
    private val web = LinkEntity(id = 2, blockId = 1, url = "https://www.example.com/notes", type = "WEB", title = "Course notes")

    private fun card(
        link: LinkEntity,
        onOpen: (String) -> Unit = {},
        onPlay: (YouTubeRef) -> Unit = {},
        onNote: (String) -> Unit = {},
        onRemove: () -> Unit = {},
    ) = rule.setContent { IronwebTheme { LinkCard(link, onOpen, onPlay, onNote, onRemove) } }

    @Test fun webCardShowsTitleDomainAndOnlyBrowserAction() {
        var opened: String? = null
        card(web, onOpen = { opened = it })
        rule.onNodeWithText("Course notes").assertIsDisplayed()
        rule.onNodeWithText("example.com").assertIsDisplayed()
        rule.onNodeWithText("Play").assertDoesNotExist()
        rule.onNodeWithText("Open in browser").performClick()
        assertEquals("https://www.example.com/notes", opened)
    }

    @Test fun youtubeCardWithoutTitleShowsIdTailPlayAndYouTubeFallback() {
        var played: YouTubeRef? = null
        var opened: String? = null
        card(yt.copy(lastPositionSec = 125), onPlay = { played = it }, onOpen = { opened = it })
        rule.onNodeWithText("YouTube video …WgXcQ").assertIsDisplayed()
        rule.onNodeWithText("Resume at 2:05").assertIsDisplayed()
        rule.onNodeWithTag(LinkTags.FINISHED).assertDoesNotExist()
        rule.onNodeWithText("Play").performClick()
        assertEquals(YouTubeRef("dQw4w9WgXcQ", 0), played)
        rule.onNodeWithText("Open in YouTube").performClick()
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", opened)
    }

    @Test fun finishedCheckShown() {
        card(yt.copy(finishedDate = "2026-10-12"))
        rule.onNodeWithTag(LinkTags.FINISHED, useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Resume at", substring = true).assertDoesNotExist()
    }

    @Test fun invalidStoredLinkShowsCantOpenWithRemove() {
        var removed = 0
        var opened = 0
        card(web.copy(url = "javascript:alert(1)", title = ""), onOpen = { opened++ }, onRemove = { removed++ })
        rule.onNodeWithText("This link can't be opened").assertIsDisplayed()
        rule.onNodeWithText("Open in browser").assertDoesNotExist()
        rule.onNodeWithText("Remove").performClick()
        assertEquals(1, removed)
        assertEquals(0, opened)
    }

    @Test fun noteEditIsSavedAfterDebounce() {
        val notes = mutableListOf<String>()
        rule.mainClock.autoAdvance = false
        card(web, onNote = { notes += it })
        rule.onNodeWithTag(LinkTags.NOTE).performTextInput("slide 12")
        rule.mainClock.advanceTimeBy(NOTE_DEBOUNCE_MS / 2)
        assertEquals(emptyList<String>(), notes)
        rule.mainClock.advanceTimeBy(NOTE_DEBOUNCE_MS + 100)
        rule.waitForIdle()
        assertEquals(listOf("slide 12"), notes)
    }

    @Test fun pendingNoteIsSavedOnDispose() {
        val notes = mutableListOf<String>()
        var show by mutableStateOf(true)
        rule.setContent { IronwebTheme { if (show) LinkCard(web, {}, {}, { notes += it }, {}) else Text("gone") } }
        rule.onNodeWithTag(LinkTags.NOTE).performTextInput("chapter 4")
        show = false
        rule.waitForIdle()
        assertEquals("chapter 4", notes.last())
    }

    @Test fun placeholderOnErrorShowsCopyAndActions() {
        var opened = 0
        var removed = 0
        rule.setContent {
            IronwebTheme { VideoPlaceholder(PlaceholderReason.UNPLAYABLE, onOpenInYouTube = { opened++ }, onRemove = { removed++ }) }
        }
        rule.onNodeWithText(UNPLAYABLE_TEXT).assertIsDisplayed()
        rule.onNodeWithText("Try again").assertDoesNotExist()
        rule.onNodeWithText("Open in YouTube").performClick()
        rule.onNodeWithText("Remove link").performClick()
        assertEquals(1, opened)
        assertEquals(1, removed)
    }

    @Test fun offlinePlaceholderAsksToCheckConnection() {
        var retries = 0
        rule.setContent {
            IronwebTheme { VideoPlaceholder(PlaceholderReason.OFFLINE, onOpenInYouTube = {}, onRemove = {}, onRetry = { retries++ }) }
        }
        rule.onNodeWithText("Check your connection", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test fun editorPreviewLine() {
        var raw by mutableStateOf("example.com/page")
        rule.setContent { IronwebTheme { Column { LinkPreviewLine(raw) } } }
        rule.onNodeWithText("example.com").assertIsDisplayed()
        raw = "youtu.be/dQw4w9WgXcQ?t=120"
        rule.onNodeWithText("YouTube video, starts at 2:00").assertIsDisplayed()
        raw = "file:///etc/passwd"
        rule.onNodeWithText("That link can't be opened. Use an http or https link.").assertIsDisplayed()
        raw = ""
        rule.onNodeWithTag(LINK_PREVIEW_TAG).assertDoesNotExist()
    }

    @Test fun plateLinkChipOpensLinks() {
        var opens = 0
        val item = BlockItem(
            Block(1, "Linear algebra", 600, 660, Category.STUDY, Recurrence.once(LocalDate.of(2026, 10, 12))),
            completed = false, overlapping = false, links = listOf(yt, web),
        )
        rule.setContent { IronwebTheme { Plate(item, is24h = true, onToggle = {}, onClick = {}, onOpenLinks = { opens++ }) } }
        rule.onNodeWithText("2 links of Linear algebra").assertDoesNotExist()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("2 links of Linear algebra")).performClick()
        assertEquals(1, opens)
    }
}
