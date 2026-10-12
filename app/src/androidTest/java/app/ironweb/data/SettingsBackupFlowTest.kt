package app.ironweb.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.ui.settings.BackupDialog
import app.ironweb.ui.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsBackupFlowTest {
    private lateinit var db: IronwebDatabase
    private lateinit var repo: Repository
    private val settings = MutableStateFlow(Settings())
    private var reschedules = 0
    private val today = LocalDate.of(2026, 10, 12)

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = IronwebDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
        repo = Repository(db, settings, clock = { today }, onChanged = {}, applySettings = { s -> settings.value = s })
    }

    @After fun tearDown() { db.close(); Dispatchers.resetMain() }

    private fun vm() = SettingsViewModel(
        repo, settings, { t -> settings.value = t(settings.value) }, { reschedules++ }, recomputeDelayMs = 0,
    )

    @Test fun invalidJsonShowsReadableErrorAndKeepsData() = runTest {
        repo.saveBlock(Block(0, "Keep me", 60, 120, Category.WORK, Recurrence.once(today)), emptyList())
        val vm = vm()
        vm.chooseImport { Result.success("this is not json") }
        val confirm = vm.dialog.value as BackupDialog.ConfirmImport
        vm.confirmImport()
        val err = vm.dialog.value as BackupDialog.Error
        assertTrue(err.message, err.message.isNotBlank())
        assertTrue(err.message, !err.message.contains("Exception") && !err.message.contains("\tat "))
        assertEquals(listOf("Keep me"), db.blockDao().all().map { it.title })
        assertEquals("this is not json", confirm.json)
    }

    @Test fun unreadableFileShowsErrorWithoutConfirm() = runTest {
        val vm = vm()
        vm.chooseImport { Result.failure(IllegalArgumentException("That file is larger than 20 MB, so it can't be an Ironweb backup.")) }
        assertEquals(
            BackupDialog.Error("Import failed", "That file is larger than 20 MB, so it can't be an Ironweb backup."),
            vm.dialog.value,
        )
    }

    @Test fun exportThenImportRoundTripsAndReschedules() = runTest {
        repo.saveBlock(Block(0, "Round trip", 60, 120, Category.STUDY, Recurrence.once(today)), emptyList())
        val vm = vm()
        var written = ""
        vm.export { written = it; Result.success(Unit) }
        db.blockDao().all().forEach { repo.deleteBlock(it.id) }
        vm.chooseImport { Result.success(written) }
        vm.confirmImport()
        assertEquals(BackupDialog.None, vm.dialog.value)
        assertEquals("Backup saved", vm.messages.first())
        assertEquals("Backup restored", vm.messages.first())
        assertEquals(listOf("Round trip"), db.blockDao().all().filter { !it.archived }.map { it.title })
        assertEquals(1, reschedules)
    }

    @Test fun reminderSettingsReschedule_othersDoNot() = runTest {
        val vm = vm()
        vm.setDefaultLead(15); vm.setSummaryMinute(500); vm.setStreakCheckMinute(1100)
        assertEquals(3, reschedules)
        vm.setSound(true); vm.setWeekStart(java.time.DayOfWeek.SUNDAY); vm.setWeeklyBonusMax(999)
        assertEquals(3, reschedules)
        assertEquals(200, settings.value.weeklyBonusMax)
        assertEquals(15, settings.value.defaultLeadMinutes)
    }

    @Test fun multiplierChangeRecomputesTodaysXp() = runTest {
        val id = repo.saveBlock(Block(0, "Study", 60, 120, Category.STUDY, Recurrence.once(today)), emptyList())
        repo.setCompleted(id, today, true)
        val before = repo.observeTotals().first().totalXp
        val vm = vm()
        vm.setMultiplier(Category.STUDY, 2.0)
        kotlinx.coroutines.delay(300)
        val after = repo.observeTotals().first().totalXp
        assertTrue("xp $before -> $after", after > before)
        assertEquals(2.0, settings.value.multipliers.getValue(Category.STUDY), 0.0)
    }
}
