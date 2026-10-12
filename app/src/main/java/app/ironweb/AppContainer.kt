package app.ironweb

import android.content.Context
import app.ironweb.data.Repository
import app.ironweb.data.SettingsStore
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.work.ReminderScheduler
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

    /** Real reminders + change hook; called from IronwebApp.onCreate (kept out of init so tests can build a bare container). */
    fun installBackgroundWork() {
        val scheduler = ReminderScheduler(appContext, { repository }, settingsStore.settings)
        reminderRescheduler = scheduler
        onChanged = {
            scheduler.rescheduleAll()
            WidgetHooks.refresh(appContext)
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
