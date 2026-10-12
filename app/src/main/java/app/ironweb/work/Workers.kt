package app.ironweb.work

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.ironweb.AppContainer
import app.ironweb.IronwebApp
import app.ironweb.R
import app.ironweb.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Workers {
    private const val SWEEP = "reminder_sweep"
    private const val SUMMARY = "daily_summary"
    private const val STREAK = "streak_check"

    /** Delay from [now] until the next occurrence of [minuteOfDay] (tomorrow if already passed). */
    fun delayUntil(now: LocalDateTime, minuteOfDay: Int): Duration {
        var at = now.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        if (!at.isAfter(now)) at = at.plusDays(1)
        return Duration.between(now, at)
    }

    suspend fun enqueueDaily(context: Context, container: AppContainer) =
        enqueueDaily(context, container.settingsStore.settings.first())

    fun enqueueDaily(context: Context, s: Settings) {
        val wm = WorkManager.getInstance(context)
        val now = LocalDateTime.now()
        wm.enqueueUniqueWork(
            SUMMARY, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DailySummaryWorker>().setInitialDelay(delayUntil(now, s.summaryMinute)).build(),
        )
        wm.enqueueUniqueWork(
            STREAK, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<StreakAtRiskWorker>().setInitialDelay(delayUntil(now, s.streakCheckMinute)).build(),
        )
    }

    fun enqueueAll(context: Context, container: AppContainer) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SWEEP, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderSweepWorker>(6, TimeUnit.HOURS).build(),
        )
        CoroutineScope(Dispatchers.Default).launch { runCatching { enqueueDaily(context, container) } }
    }
}

private val Context.container get() = (applicationContext as IronwebApp).container

class ReminderSweepWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val r = applicationContext.container.reminderRescheduler
        if (r is ReminderScheduler) r.rescheduleNow() else r.rescheduleAll()
        return Result.success()
    }
}

class DailySummaryWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        runCatching {
            val today = LocalDate.now()
            c.repository.ensureQuests(today)
            val day = c.repository.observeDay(today).first()
            val n = NotificationCompat.Builder(applicationContext, Channels.DAILY_SUMMARY)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Today: ${day.items.size} blocks")
                .setContentText("${day.quests.size} quests waiting. Forge on.")
                .setContentIntent(Notify.openDay(applicationContext, today.toEpochDay(), 1))
                .setAutoCancel(true).build()
            Notify.post(applicationContext, 1, n)
        }
        Workers.enqueueDaily(applicationContext, c)
        return Result.success()
    }
}

class StreakAtRiskWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        runCatching {
            val today = LocalDate.now()
            val day = c.repository.observeDay(today).first()
            if (day.items.isNotEmpty() && day.items.none { it.completed }) {
                val streak = c.repository.observeTotals().first().streak
                val n = NotificationCompat.Builder(applicationContext, Channels.STREAK)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Streak at risk")
                    .setContentText(if (streak > 0) "Complete one block to keep your $streak-day streak." else "Complete one block today to start a streak.")
                    .setContentIntent(Notify.openDay(applicationContext, today.toEpochDay(), 2))
                    .setAutoCancel(true).build()
                Notify.post(applicationContext, 2, n)
            }
        }
        Workers.enqueueDaily(applicationContext, c)
        return Result.success()
    }
}
