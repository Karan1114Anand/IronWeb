package app.ironweb

import android.content.Context
import app.ironweb.data.Repository
import app.ironweb.data.SettingsStore
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.widget.WidgetUpdater
import app.ironweb.work.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /**
     * Called after every repository mutation. Empty until Tasks 17/18 wire
     * WidgetUpdater.refreshAll and ReminderScheduler.rescheduleAll.
     */
    @Volatile var onChanged: () -> Unit = {}

    /** No-op until Task 17 installs the real ReminderScheduler. */
    @Volatile var reminderRescheduler: ReminderRescheduler = ReminderRescheduler {}

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Real reminders + change hook; called from IronwebApp.onCreate (kept out of init so tests can build a bare container). */
    fun installBackgroundWork() {
        val scheduler = ReminderScheduler(appContext, { repository }, settingsStore.settings)
        reminderRescheduler = scheduler
        onChanged = {
            scheduler.rescheduleAll()
            widgetScope.launch { WidgetUpdater.refreshAll(appContext) }
        }
    }

    val db: IronwebDatabase by lazy { IronwebDatabase.build(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val repository: Repository by lazy {
        Repository(
            db, settingsStore.settings, clock = { LocalDate.now() }, onChanged = { onChanged() },
            applySettings = { new -> settingsStore.update { new } },
        )
    }
}
