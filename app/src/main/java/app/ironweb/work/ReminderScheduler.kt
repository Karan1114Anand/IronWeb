package app.ironweb.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.ironweb.ReminderRescheduler
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Arms inexact `setAndAllowWhileIdle` alarms for the next 48 hours of open block occurrences.
 * No exact-alarm permission is requested: Doze may delay a reminder by several minutes.
 */
class ReminderScheduler(
    context: Context,
    private val repository: () -> Repository,
    private val settings: Flow<Settings>,
) : ReminderRescheduler {
    private val ctx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val prefs get() = ctx.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)

    override fun rescheduleAll() {
        scope.launch { runCatching { rescheduleNow() } }
    }

    suspend fun rescheduleNow() = mutex.withLock {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val s = settings.first()
        val today = LocalDate.now(zone)
        val days = repository().observeRange(today, today.plusDays(2)).first()
        val horizon = now.plusSeconds(48 * 3600L)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val wanted = mutableSetOf<String>()
        for (day in days) for (item in day.items) {
            if (item.completed) continue
            val b = item.block
            val lead = b.reminderLeadMinutes ?: s.defaultLeadMinutes
            if (lead < 0) continue
            val at = fireTime(day.date, b.startMinute, lead, zone)
            if (at.isBefore(now) || at.isAfter(horizon)) continue
            val key = "${b.id}:${day.date.toEpochDay()}"
            wanted += key
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pending(b.id, day.date.toEpochDay(), b.title))
        }
        val old = prefs.getStringSet(KEY, emptySet()).orEmpty()
        for (stale in old - wanted) {
            val (id, epoch) = stale.split(":").map { it.toLong() }
            am.cancel(pending(id, epoch, ""))
        }
        prefs.edit().putStringSet(KEY, wanted).apply()
        // Settings changed the summary / streak-check minute: re-arm those daily jobs.
        val daily = "${s.summaryMinute}/${s.streakCheckMinute}"
        if (prefs.getString(DAILY_KEY, null) != daily) {
            Workers.enqueueDaily(ctx, s)
            prefs.edit().putString(DAILY_KEY, daily).apply()
        }
    }

    private fun pending(blockId: Long, epochDay: Long, title: String): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION)
            .putExtra(EXTRA_BLOCK, blockId).putExtra(EXTRA_EPOCH, epochDay).putExtra(EXTRA_TITLE, title)
        return PendingIntent.getBroadcast(
            ctx, requestCode(blockId, epochDay), i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        private const val KEY = "scheduled"
        private const val DAILY_KEY = "daily_minutes"
        const val EXTRA_BLOCK = "blockId"
        const val EXTRA_EPOCH = "epochDay"
        const val EXTRA_TITLE = "title"

        fun requestCode(blockId: Long, epochDay: Long): Int = (blockId * 31 + epochDay).hashCode()

        /** Local wall-clock arithmetic, then atZone: a DST gap shifts forward, an overlap resolves once (earlier offset). */
        fun fireTime(date: LocalDate, startMinute: Int, leadMinutes: Int, zone: ZoneId): Instant =
            date.atStartOfDay().plusMinutes((startMinute - leadMinutes).toLong()).atZone(zone).toInstant()
    }
}
