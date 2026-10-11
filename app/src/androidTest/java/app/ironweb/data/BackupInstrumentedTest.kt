package app.ironweb.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.db.IronwebDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BackupInstrumentedTest {
    private lateinit var db: IronwebDatabase
    private lateinit var repo: Repository
    private val settings = MutableStateFlow(Settings())
    private var changes = 0

    private fun open() = IronwebDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private fun repoFor(d: IronwebDatabase) = Repository(
        d, settings, clock = { LocalDate.parse("2026-10-12") }, onChanged = { changes++ },
        applySettings = { settings.value = it },
    )

    @Before fun setUp() { db = open(); repo = repoFor(db) }
    @After fun tearDown() { db.close() }

    private suspend fun seed(d: IronwebDatabase) {
        val b = d.backupDao()
        b.insertBlocks(listOf(
            app.ironweb.data.db.BlockEntity(5, "Lift", 60, 120, "HEALTH", "n", 15, "WEEKLY", "2026-10-01", "2026-12-01", false),
            app.ironweb.data.db.BlockEntity(9, "Old", 300, 360, "STUDY", "", null, "NONE", "2026-09-01", null, true),
        ))
        b.insertLinks(listOf(app.ironweb.data.db.LinkEntity(3, 5, "https://youtu.be/dQw4w9WgXcQ", "YOUTUBE", "V", "note", 77, "2026-10-05")))
        b.insertCompletions(listOf(app.ironweb.data.db.CompletionEntity(9, "2026-09-01", 123456789L)))
        b.insertDayRecords(listOf(app.ironweb.data.db.DayRecordEntity("2026-09-01", 1, 1, 20, 5)))
        b.insertWeekRecords(listOf(app.ironweb.data.db.WeekRecordEntity("2026-08-31", 0.1234567890123, 7)))
        b.insertBadges(listOf(app.ironweb.data.db.BadgeEntity("FIRST_BLOCK", "2026-09-01")))
        b.insertQuests(listOf(app.ironweb.data.db.QuestEntity("2026-09-01", 0, "COMPLETE_BLOCKS", 2)))
    }

    private suspend fun snapshot(d: IronwebDatabase): List<Any> = d.backupDao().let {
        listOf(it.blocks(), it.completions(), it.links(), it.dayRecords(), it.weekRecords(), it.badges(), it.quests())
    }

    @Test fun exportThenImportIntoFreshDbReproducesEverything() = runTest {
        seed(db)
        settings.value = Settings(weekStart = DayOfWeek.SUNDAY, sound = true, weeklyBonusMax = 40)
        val json = repo.exportJson()

        val db2 = open()
        try {
            val s2 = MutableStateFlow(Settings())
            val repo2 = Repository(db2, s2, clock = { LocalDate.parse("2026-10-12") }, onChanged = { changes++ }, applySettings = { s2.value = it })
            assertTrue(repo2.importJson(json).isSuccess)
            assertEquals(snapshot(db), snapshot(db2))
            assertEquals(settings.value, s2.value)
            assertEquals(json, repo2.exportJson())
        } finally { db2.close() }
    }

    @Test fun invalidJsonLeavesDataUntouched() = runTest {
        seed(db)
        val before = snapshot(db)
        val bad = listOf("", "{", "{\"version\":99,\"blocks\":[],\"completions\":[],\"links\":[],\"dayRecords\":[],\"weekRecords\":[],\"badges\":[],\"quests\":[]}")
        bad.forEach { assertTrue(repo.importJson(it).isFailure) }
        assertEquals(before, snapshot(db))
        assertEquals(0, changes)
    }

    @Test fun failureInsideTransactionRollsBack() = runTest {
        seed(db)
        val before = snapshot(db)
        val failing = Repository(db, settings, clock = { LocalDate.parse("2026-10-12") }, onChanged = { changes++ },
            applySettings = { throw IllegalStateException("boom") })
        val json = Backup.encode(BackupFile(
            blocks = emptyList(), completions = emptyList(), links = emptyList(), dayRecords = emptyList(),
            weekRecords = emptyList(), badges = emptyList(), quests = emptyList(),
        ))
        assertTrue(failing.importJson(json).isFailure)
        assertEquals(before, snapshot(db))
        assertEquals(0, changes)
    }

    @Test fun validImportReplacesAndCallsOnChangedOnce() = runTest {
        seed(db)
        val json = Backup.encode(BackupFile(
            blocks = listOf(BlockDto(1, "New", 10, 20, "WORK", recurrenceType = "DAILY", startDate = "2026-10-01")),
            completions = emptyList(), links = emptyList(), dayRecords = emptyList(),
            weekRecords = emptyList(), badges = emptyList(), quests = emptyList(),
        ))
        val r = repo.importJson(json)
        assertTrue(r.isSuccess)
        assertEquals(listOf(1L), db.backupDao().blocks().map { it.id })
        assertTrue(db.backupDao().links().isEmpty())
        assertTrue(db.backupDao().completions().isEmpty())
        assertTrue(db.backupDao().badges().isEmpty())
        assertEquals(1, changes)
    }
}
