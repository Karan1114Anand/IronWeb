package app.ironweb.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.db.BlockEntity
import app.ironweb.data.db.CompletionEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.data.db.LinkEntity
import app.ironweb.data.db.QuestEntity
import app.ironweb.data.db.WeekRecordEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DaoTest {
    private lateinit var db: IronwebDatabase

    @Before fun setUp() {
        db = IronwebDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    }

    @After fun tearDown() { db.close() }

    private fun block(title: String = "Study") = BlockEntity(
        title = title, startMinute = 60, endMinute = 120, category = "STUDY", notes = "n",
        reminderLeadMinutes = 10, recurrenceType = "DAILY", startDate = "2026-10-12", endDate = null,
    )

    @Test fun insertBlockAndReadBack() = runTest {
        val id = db.blockDao().upsert(block())
        val got = db.blockDao().get(id)
        assertNotNull(got)
        assertEquals(block().copy(id = id), got)
        assertEquals(listOf(id), db.blockDao().observeActive().first().map { it.id })
    }

    @Test fun archiveHidesFromObserveActive() = runTest {
        val a = db.blockDao().upsert(block("A"))
        val b = db.blockDao().upsert(block("B"))
        db.blockDao().archive(a)
        assertEquals(listOf(b), db.blockDao().observeActive().first().map { it.id })
        assertEquals(true, db.blockDao().get(a)!!.archived)
    }

    @Test fun completionInsertIsIdempotentAndDeleteRemoves() = runTest {
        val id = db.blockDao().upsert(block())
        db.completionDao().insert(CompletionEntity(id, "2026-10-12", 1L))
        db.completionDao().insert(CompletionEntity(id, "2026-10-12", 2L))
        assertEquals(1, db.completionDao().countAll())
        assertEquals(1, db.blockDao().countCompletions(id))
        assertEquals(listOf("2026-10-12"), db.completionDao().allDates())
        db.completionDao().delete(id, "2026-10-12")
        assertEquals(0, db.completionDao().countAll())
    }

    @Test fun countBetweenRespectsInclusiveBounds() = runTest {
        val id = db.blockDao().upsert(block())
        listOf("2026-10-09", "2026-10-10", "2026-10-12", "2026-10-14", "2026-10-15").forEach {
            db.completionDao().insert(CompletionEntity(id, it, 0L))
        }
        assertEquals(3, db.completionDao().countBetween("2026-10-10", "2026-10-14"))
        assertEquals(0, db.completionDao().countBetween("2026-10-16", "2026-10-20"))
        assertEquals(
            listOf("2026-10-10", "2026-10-12", "2026-10-14"),
            db.completionDao().observeBetween("2026-10-10", "2026-10-14").first().map { it.date }.sorted(),
        )
    }

    @Test fun hardDeleteCascadesLinks() = runTest {
        val id = db.blockDao().upsert(block())
        db.linkDao().upsert(LinkEntity(blockId = id, url = "https://youtu.be/x", type = "YOUTUBE", title = "t", progressNote = "", lastPositionSec = 0, finishedDate = "2026-10-12"))
        db.linkDao().upsert(LinkEntity(blockId = id, url = "https://e.com", type = "WEB", title = "w", progressNote = "", lastPositionSec = 0, finishedDate = null))
        assertEquals(2, db.linkDao().forBlock(id).first().size)
        assertEquals(1, db.linkDao().countFinished())
        assertEquals(1, db.linkDao().countFinishedOn("2026-10-12"))
        assertEquals(2, db.linkDao().countForBlocks(listOf(id)))
        db.blockDao().deleteHard(id)
        assertNull(db.blockDao().get(id))
        assertEquals(0, db.linkDao().forBlock(id).first().size)
        assertEquals(0, db.linkDao().countFinished())
    }

    @Test fun sumAllXpAddsTaskXpQuestBonusAndWeekBonus() = runTest {
        db.recordDao().upsertDay(DayRecordEntity("2026-10-12", 3, 3, 100, 25))
        db.recordDao().upsertDay(DayRecordEntity("2026-10-13", 2, 1, 40, 0))
        db.recordDao().upsertWeek(WeekRecordEntity("2026-10-12", 0.8, 50))
        assertEquals(215, db.recordDao().sumAllXp())
        assertEquals(2, db.recordDao().observeDays("2026-10-12", "2026-10-13").first().size)
        assertEquals(1, db.recordDao().observeDays("2026-10-13", "2026-10-20").first().size)
        assertEquals(100, db.recordDao().dayRecord("2026-10-12")!!.taskXp)
        assertEquals(50, db.recordDao().weekRecord("2026-10-12")!!.bonus)
    }

    @Test fun sumAllXpIsZeroWhenEmpty() = runTest {
        assertEquals(0, db.recordDao().sumAllXp())
    }

    @Test fun questInsertAllThenForDateReturnsStoredOrder() = runTest {
        db.questDao().insertAll(listOf(
            QuestEntity("2026-10-12", 2, "C", 3),
            QuestEntity("2026-10-12", 0, "A", 1),
            QuestEntity("2026-10-12", 1, "B", 2),
            QuestEntity("2026-10-13", 0, "Z", 9),
        ))
        assertEquals(listOf("A", "B", "C"), db.questDao().forDate("2026-10-12").map { it.type })
    }
}
