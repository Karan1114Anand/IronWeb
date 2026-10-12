package app.ironweb.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.db.BadgeEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.data.db.LinkEntity
import app.ironweb.data.db.WeekRecordEntity
import app.ironweb.domain.BadgeKey
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.DayProgress
import app.ironweb.domain.Quest
import app.ironweb.domain.QuestType
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: IronwebDatabase
    private lateinit var repo: Repository
    private val settings = MutableStateFlow(Settings())
    private var today = d("2026-10-12") // a Monday
    private var changes = 0

    private fun d(s: String) = LocalDate.parse(s)

    @Before fun setUp() {
        db = IronwebDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
        repo = Repository(db, settings, clock = { today }, onChanged = { changes++ })
    }

    @After fun tearDown() { db.close() }

    private fun block(
        title: String = "Study",
        start: Int = 60,
        end: Int = 120,
        category: Category = Category.WORK,
        type: RecurrenceType = RecurrenceType.DAILY,
        from: String = "2026-10-01",
        id: Long = 0,
    ) = Block(id, title, start, end, category, Recurrence(type, d(from)))

    private suspend fun record(date: String) = db.recordDao().dayRecord(date)
    private suspend fun totalXp() = repo.observeTotals().first().totalXp

    private suspend fun assertRejected(action: suspend () -> Unit) {
        try {
            action()
            fail("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test fun recurringBlockCompletedOnTwoDates() = runTest {
        val id = repo.saveBlock(block(from = "2026-10-10"), emptyList())
        repo.setCompleted(id, d("2026-10-11"), true)
        repo.setCompleted(id, d("2026-10-12"), true)

        assertEquals(DayRecordEntity("2026-10-11", 1, 1, 100, 0), record("2026-10-11"))
        assertEquals(DayRecordEntity("2026-10-12", 1, 1, 100, 0), record("2026-10-12"))
        val totals = repo.observeTotals().first()
        assertEquals(200, totals.totalXp)
        assertEquals(2, totals.streak)
        assertEquals(2, totals.level.level) // 100 XP to reach level 2, 100 of 283 into it
        assertEquals(100, totals.level.xpIntoLevel)
        val day = repo.observeDay(d("2026-10-12")).first()
        assertEquals(listOf(id), day.items.map { it.block.id })
        assertTrue(day.items.single().completed)
        assertEquals(DayProgress(1, 1), day.progress)
        assertEquals(100, day.xp)
        assertEquals(3, changes)
    }

    @Test fun togglingCompletionTwiceIsIdempotent() = runTest {
        val a = repo.saveBlock(block("A"), emptyList())
        repo.saveBlock(block("B", start = 200, end = 260), emptyList())

        repo.setCompleted(a, today, true)
        repo.setCompleted(a, today, true)
        assertEquals(1, db.completionDao().countAll())
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 50, 0), record("2026-10-12"))
        assertEquals(50, totalXp())

        repo.setCompleted(a, today, false)
        repo.setCompleted(a, today, false)
        assertEquals(0, db.completionDao().countAll())
        assertEquals(DayRecordEntity("2026-10-12", 2, 0, 0, 0), record("2026-10-12"))
        assertEquals(0, totalXp())
        assertEquals(6, changes)
    }

    @Test fun deletingBlockWithCompletionsArchivesAndKeepsPast() = runTest {
        today = d("2026-10-10")
        val id = repo.saveBlock(block(), emptyList())
        repo.setCompleted(id, today, true)
        today = d("2026-10-11")
        repo.setCompleted(id, today, true)
        today = d("2026-10-12")
        assertEquals(200, totalXp())

        repo.deleteBlock(id)

        assertTrue(db.blockDao().get(id)!!.archived)
        assertEquals(DayRecordEntity("2026-10-10", 1, 1, 100, 0), record("2026-10-10"))
        assertEquals(DayRecordEntity("2026-10-11", 1, 1, 100, 0), record("2026-10-11"))
        assertNull(record("2026-10-12"))
        assertEquals(200, totalXp())
        assertEquals(2, db.completionDao().countAll())
        // History still shows the completed block on a past day; today no longer schedules it.
        assertEquals(listOf(id), repo.observeDay(d("2026-10-11")).first().items.map { it.block.id })
        assertEquals(emptyList<Long>(), repo.observeDay(today).first().items.map { it.block.id })
        // An archived block can no longer be edited or completed from today on.
        assertRejected { repo.saveBlock(block(id = id), emptyList()) }
        assertRejected { repo.setCompleted(id, today, true) }
    }

    @Test fun deletingBlockDropsTodaysCompletionAndHardDeletesWithoutHistory() = runTest {
        today = d("2026-10-11")
        val kept = repo.saveBlock(block("Kept"), emptyList())
        repo.setCompleted(kept, today, true)
        today = d("2026-10-12")
        repo.setCompleted(kept, today, true)
        assertEquals(200, totalXp())

        repo.deleteBlock(kept)
        assertTrue(db.blockDao().get(kept)!!.archived)
        assertEquals(1, db.completionDao().countAll())
        assertNull(record("2026-10-12"))
        assertEquals(100, totalXp())

        val fresh = repo.saveBlock(block("Fresh"), listOf(LinkDraft(url = "https://example.com")))
        repo.setCompleted(fresh, today, true)
        repo.deleteBlock(fresh) // only completion was today's, which is dropped: hard delete
        assertNull(db.blockDao().get(fresh))
        assertEquals(1, db.completionDao().countAll())
        assertNull(record("2026-10-12"))
        assertEquals(100, totalXp())
    }

    @Test fun editingBlockLeavesPastRecordButUpdatesToday() = runTest {
        settings.value = Settings(multipliers = Category.entries.associateWith { 1.0 } + (Category.STUDY to 2.0))
        today = d("2026-10-11")
        val a = repo.saveBlock(block("A", 60, 120), emptyList())
        val b = repo.saveBlock(block("B", 120, 180), emptyList())
        repo.setCompleted(a, today, true)
        today = d("2026-10-12")
        repo.setCompleted(a, today, true)
        assertEquals(DayRecordEntity("2026-10-11", 2, 1, 50, 0), record("2026-10-11"))
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 50, 0), record("2026-10-12"))

        val saved = repo.saveBlock(block("A", 600, 660, Category.STUDY, id = a), emptyList())
        assertEquals(a, saved)
        assertEquals(DayRecordEntity("2026-10-11", 2, 1, 50, 0), record("2026-10-11"))
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 100, 0), record("2026-10-12"))
        assertEquals(150, totalXp())
        assertEquals(600, db.blockDao().get(a)!!.startMinute)
        assertEquals(listOf(b, a), repo.observeDay(today).first().items.map { it.block.id })

        // Moving B onto A flags both as overlapping; nothing else changes.
        repo.moveBlock(b, 630, 700)
        val day = repo.observeDay(today).first()
        assertEquals(listOf(a, b), day.items.map { it.block.id })
        assertEquals(listOf(true, true), day.items.map { it.overlapping })
        assertEquals(DayRecordEntity("2026-10-11", 2, 1, 50, 0), record("2026-10-11"))
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 100, 0), record("2026-10-12"))

        // Making A start tomorrow drops today's completion of A but keeps the past.
        repo.saveBlock(block("A", 600, 660, Category.STUDY, from = "2026-10-13", id = a), emptyList())
        assertEquals(DayRecordEntity("2026-10-12", 1, 0, 0, 0), record("2026-10-12"))
        assertEquals(DayRecordEntity("2026-10-11", 2, 1, 50, 0), record("2026-10-11"))
        assertEquals(50, totalXp())
    }

    @Test fun saveBlockUpdatesByIdAndSyncsLinks() = runTest {
        val id = repo.saveBlock(
            block(),
            listOf(LinkDraft(url = "https://youtu.be/dQw4w9WgXcQ", title = "v"), LinkDraft(url = "https://example.com", title = "w")),
        )
        val links = db.linkDao().forBlockOnce(id)
        assertEquals(listOf("YOUTUBE", "WEB"), links.map { it.type })
        repo.recordVideoProgress(links[0].id, 500, 1000, today)

        val again = repo.saveBlock(block("Renamed", id = id), listOf(LinkDraft(id = links[0].id, url = "https://youtu.be/dQw4w9WgXcQ", title = "v2")))
        assertEquals(id, again)
        assertEquals("Renamed", db.blockDao().get(id)!!.title)
        assertEquals(1, db.blockDao().observeAll().first().size)
        assertEquals(
            listOf(LinkEntity(links[0].id, id, "https://youtu.be/dQw4w9WgXcQ", "YOUTUBE", "v2", "", 500, null)),
            db.linkDao().forBlockOnce(id),
        )
        assertRejected { repo.saveBlock(block(id = 999), emptyList()) }

        val copy = repo.duplicateBlock(id)
        assertEquals(listOf(id, copy), repo.observeDay(today).first().items.map { it.block.id })
        assertEquals(listOf("https://youtu.be/dQw4w9WgXcQ"), db.linkDao().forBlockOnce(copy).map { it.url })
        assertEquals(listOf(0), db.linkDao().forBlockOnce(copy).map { it.lastPositionSec })
        assertEquals(listOf(true, true), repo.observeDay(today).first().items.map { it.overlapping })
    }

    @Test fun zeroScheduledDay() = runTest {
        repo.saveBlock(block(type = RecurrenceType.NONE, from = "2026-10-20"), emptyList())
        repo.ensureQuests(today)
        repo.awardPendingWeeks(today)

        val day = repo.observeDay(today).first()
        assertEquals(emptyList<BlockItem>(), day.items)
        assertEquals(DayProgress(0, 0), day.progress)
        assertEquals(0, day.xp)
        assertEquals(emptyList<QuestState>(), day.quests)
        assertNull(record("2026-10-12"))
        assertEquals(emptyList<String>(), db.questDao().forDate("2026-10-12").map { it.type })
        val totals = repo.observeTotals().first()
        assertEquals(Totals(0, totals.level, 0, 0.0, emptySet()), totals)
        assertEquals(1, totals.level.level)
        assertEquals(0, totals.level.xpIntoLevel)
        assertEquals(0, db.recordDao().allWeeks().size)
    }

    @Test fun weeklyBonusAwardedOnceAndFrozen() = runTest {
        today = d("2026-10-05") // Monday
        val id = repo.saveBlock(block(from = "2026-10-05"), emptyList())
        repo.setCompleted(id, today, true)
        today = d("2026-10-06")
        repo.setCompleted(id, today, true)

        today = d("2026-10-11") // Sunday: week 10-05..10-11 has not ended yet
        repo.awardPendingWeeks(today)
        assertNull(db.recordDao().weekRecord("2026-10-05"))

        today = d("2026-10-13")
        repo.awardPendingWeeks(today)
        // 10-07..10-11 had the block scheduled and untouched: materialized as 0% days. avg = 2/7.
        assertEquals(DayRecordEntity("2026-10-09", 1, 0, 0, 0), record("2026-10-09"))
        assertEquals(WeekRecordEntity("2026-10-05", 2.0 / 7, 20), db.recordDao().weekRecord("2026-10-05"))
        assertEquals(220, db.recordDao().sumAllXp())
        assertEquals(220, totalXp())

        repo.awardPendingWeeks(today)
        assertEquals(1, db.recordDao().allWeeks().size)
        assertEquals(220, totalXp())

        // Completing a past day of an awarded week changes that day's XP but never the frozen bonus.
        repo.setCompleted(id, d("2026-10-07"), true)
        assertEquals(DayRecordEntity("2026-10-07", 1, 1, 100, 0), record("2026-10-07"))
        repo.awardPendingWeeks(today)
        assertEquals(WeekRecordEntity("2026-10-05", 2.0 / 7, 20), db.recordDao().weekRecord("2026-10-05"))
        assertEquals(320, totalXp())
    }

    @Test fun weeklyBonusUsesSundayWeekStart() = runTest {
        settings.value = Settings(weekStart = DayOfWeek.SUNDAY, weeklyBonusMax = 100)
        today = d("2026-10-10") // Saturday, last day of the Sunday week 10-04..10-10
        val id = repo.saveBlock(block(type = RecurrenceType.NONE, from = "2026-10-10"), emptyList())
        repo.setCompleted(id, today, true)
        today = d("2026-10-11") // Sunday: new week
        repo.awardPendingWeeks(today)
        assertEquals(WeekRecordEntity("2026-10-04", 1.0, 100), db.recordDao().weekRecord("2026-10-04"))
        assertEquals(200, totalXp())
    }

    @Test fun questsForZeroOneAndManyBlocks() = runTest {
        repo.ensureQuests(today)
        assertEquals(0, db.questDao().forDate("2026-10-12").size)

        val single = repo.saveBlock(block("Work", 60, 120), emptyList())
        repo.ensureQuests(today)
        assertEquals(
            listOf(Quest(QuestType.FULL_DAY, 100), Quest(QuestType.KEEP_STREAK, 1)),
            repo.observeDay(today).first().quests.map { it.quest },
        )

        // Quests are picked once per day: adding blocks later does not regenerate them.
        repo.saveBlock(block("Gym", 200, 260, Category.HEALTH), emptyList())
        repo.ensureQuests(today)
        assertEquals(listOf("FULL_DAY", "KEEP_STREAK"), db.questDao().forDate("2026-10-12").map { it.type })

        // Many blocks on a fresh day: Complete 3, Study 60 min, Finish a video (YouTube link present).
        val tomorrow = d("2026-10-13")
        repo.saveBlock(
            block("Lecture", 300, 360, Category.STUDY),
            listOf(LinkDraft(url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"), LinkDraft(url = "https://example.com")),
        )
        repo.ensureQuests(tomorrow)
        assertEquals(
            listOf(Quest(QuestType.COMPLETE_BLOCKS, 3), Quest(QuestType.STUDY_MINUTES, 60), Quest(QuestType.FINISH_VIDEO, 1)),
            repo.observeDay(tomorrow).first().quests.map { it.quest },
        )

        // Past days never get quests.
        repo.ensureQuests(d("2026-10-11"))
        assertEquals(0, db.questDao().forDate("2026-10-11").size)
        assertTrue(single > 0)
    }

    @Test fun allQuestsDoneAddsBonusToDayRecord() = runTest {
        val id = repo.saveBlock(block(), emptyList())
        repo.ensureQuests(today)
        repo.setCompleted(id, today, true)

        assertEquals(DayRecordEntity("2026-10-12", 1, 1, 100, 50), record("2026-10-12"))
        val day = repo.observeDay(today).first()
        assertEquals(150, day.xp)
        assertEquals(
            listOf(QuestState(Quest(QuestType.FULL_DAY, 100), 100, true), QuestState(Quest(QuestType.KEEP_STREAK, 1), 1, true)),
            day.quests,
        )
        assertEquals(150, totalXp())

        repo.setCompleted(id, today, false)
        assertEquals(DayRecordEntity("2026-10-12", 1, 0, 0, 0), record("2026-10-12"))
        assertEquals(0, totalXp())
    }

    @Test fun observeAndDeleteLinks() = runTest {
        val id = repo.saveBlock(
            block(title = "Lecture"),
            listOf(LinkDraft(url = "https://youtu.be/dQw4w9WgXcQ"), LinkDraft(url = "example.com/notes")),
        )
        val links = repo.observeLinks(id).first()
        assertEquals(listOf("https://youtu.be/dQw4w9WgXcQ", "example.com/notes"), links.map { it.url })
        assertEquals("Lecture", repo.blockTitle(id))
        assertEquals(links[0], repo.observeLink(links[0].id).first())

        repo.recordVideoProgress(links[0].id, 900, 1000, today)
        val before = changes
        repo.deleteLink(links[0].id)
        assertEquals(before + 1, changes)
        assertNull(repo.observeLink(links[0].id).first())
        assertEquals(listOf(links[1].id), repo.observeLinks(id).first().map { it.id })
        assertEquals(0, db.linkDao().countFinishedOn(today.toString()))
        repo.deleteLink(links[0].id) // already gone: no-op, no throw
    }

    @Test fun videoProgressFinishesAtEightyPercentAndGivesNoXp() = runTest {
        val id = repo.saveBlock(block(), listOf(LinkDraft(url = "https://youtu.be/dQw4w9WgXcQ", title = "Talk")))
        val linkId = db.linkDao().forBlockOnce(id).single().id

        repo.recordVideoProgress(linkId, 799, 1000, today)
        assertEquals(799, db.linkDao().get(linkId)!!.lastPositionSec)
        assertNull(db.linkDao().get(linkId)!!.finishedDate)

        repo.recordVideoProgress(linkId, 800, 1000, today)
        assertEquals("2026-10-12", db.linkDao().get(linkId)!!.finishedDate)

        repo.recordVideoProgress(linkId, 10, 1000, d("2026-10-13"))
        assertEquals(10, db.linkDao().get(linkId)!!.lastPositionSec)
        assertEquals("2026-10-12", db.linkDao().get(linkId)!!.finishedDate)

        repo.recordVideoProgress(linkId, 50, 0, today)
        assertEquals(50, db.linkDao().get(linkId)!!.lastPositionSec)

        repo.saveProgressNote(linkId, "stopped at slide 12")
        assertEquals("stopped at slide 12", db.linkDao().get(linkId)!!.progressNote)

        assertEquals(1, db.linkDao().countFinished())
        assertEquals(0, totalXp())
        assertEquals(0, repo.observeDay(today).first().xp)
        assertEquals(emptySet<BadgeKey>(), repo.observeTotals().first().badges)
    }

    @Test fun firstCompletionUnlocksBadgeOnce() = runTest {
        val id = repo.saveBlock(block(), emptyList())
        val event = async(start = CoroutineStart.UNDISPATCHED) { repo.newBadges.first() }
        repo.setCompleted(id, today, true)
        assertEquals(BadgeKey.FIRST_BLOCK, event.await())
        assertEquals(listOf(BadgeEntity("FIRST_BLOCK", "2026-10-12")), db.badgeDao().all())
        assertEquals(setOf(BadgeKey.FIRST_BLOCK), repo.observeTotals().first().badges)

        repo.setCompleted(id, today, false)
        today = d("2026-10-13")
        repo.setCompleted(id, today, true)
        assertEquals(listOf(BadgeEntity("FIRST_BLOCK", "2026-10-12")), db.badgeDao().all())
        assertEquals(setOf(BadgeKey.FIRST_BLOCK), repo.observeTotals().first().badges)
    }

    @Test fun completionOnNonOccurringDateIsRejected() = runTest {
        val weekly = repo.saveBlock(block(type = RecurrenceType.WEEKLY, from = "2026-10-12"), emptyList())
        val once = repo.saveBlock(block(type = RecurrenceType.NONE, from = "2026-10-14"), emptyList())
        val before = changes

        assertRejected { repo.setCompleted(weekly, d("2026-10-13"), true) }
        assertRejected { repo.setCompleted(weekly, d("2026-10-05"), true) }
        assertRejected { repo.setCompleted(once, today, true) }
        assertRejected { repo.setCompleted(12345, today, true) }

        assertEquals(0, db.completionDao().countAll())
        assertEquals(before, changes)
        repo.setCompleted(weekly, today, true)
        assertEquals(1, db.completionDao().countAll())
        assertFalse(db.blockDao().get(weekly)!!.archived)
    }

    @Test fun futureDateIsRejectedTodayAccepted() = runTest {
        val id = repo.saveBlock(block(), emptyList())
        val before = changes
        assertRejected { repo.setCompleted(id, d("2026-10-13"), true) }
        assertEquals(0, db.completionDao().countAll())
        assertNull(record("2026-10-13"))
        assertEquals(before, changes)

        repo.setCompleted(id, today, true)
        assertEquals(1, db.completionDao().countAll())
        assertEquals(DayRecordEntity("2026-10-12", 1, 1, 100, 0), record("2026-10-12"))
        assertEquals(before + 1, changes)
    }

    @Test fun archivedBlockHistoryIsReadOnly() = runTest {
        today = d("2026-10-10")
        val x = repo.saveBlock(block("X"), emptyList())
        repo.setCompleted(x, today, true)
        today = d("2026-10-12")
        repo.deleteBlock(x)
        assertTrue(db.blockDao().get(x)!!.archived)
        assertEquals(DayRecordEntity("2026-10-10", 1, 1, 100, 0), record("2026-10-10"))
        assertEquals(100, totalXp())
        assertTrue(repo.observeDay(d("2026-10-10")).first().items.single().completed)
        val before = changes

        assertRejected { repo.setCompleted(x, d("2026-10-10"), false) }
        assertRejected { repo.setCompleted(x, d("2026-10-11"), true) }

        assertEquals(DayRecordEntity("2026-10-10", 1, 1, 100, 0), record("2026-10-10"))
        assertNull(record("2026-10-11"))
        assertEquals(100, totalXp())
        assertEquals(1, db.completionDao().countAll())
        assertEquals(before, changes)
    }

    @Test fun recomputeTodayAppliesNewMultipliers() = runTest {
        val id = repo.saveBlock(block(category = Category.STUDY), emptyList())
        repo.saveBlock(block("Other", 200, 260), emptyList())
        repo.setCompleted(id, today, true)
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 50, 0), record("2026-10-12"))

        settings.value = Settings(multipliers = Category.entries.associateWith { 1.0 } + (Category.STUDY to 1.5))
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 50, 0), record("2026-10-12"))
        val before = changes
        repo.recomputeToday()
        assertEquals(DayRecordEntity("2026-10-12", 2, 1, 75, 0), record("2026-10-12"))
        assertEquals(75, totalXp())
        assertEquals(before + 1, changes)
    }

    @Test fun totalsExposeBestStreakAndBadgeDates() = runTest {
        val id = repo.saveBlock(block(from = "2026-10-01"), emptyList())
        listOf("2026-10-01", "2026-10-02", "2026-10-03", "2026-10-05").forEach { repo.setCompleted(id, d(it), true) }
        val t = repo.observeTotals().first()
        assertEquals(3, t.bestStreak)
        assertEquals(mapOf(BadgeKey.FIRST_BLOCK to d("2026-10-12")), t.badgeDates)
    }
}
