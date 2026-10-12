package app.ironweb.work

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.ironweb.IronwebApp
import app.ironweb.MainActivity
import app.ironweb.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

object Notify {
    fun canPost(ctx: Context) = android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun openDay(ctx: Context, epochDay: Long, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        ctx, requestCode,
        Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_EPOCH_DAY, epochDay)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @android.annotation.SuppressLint("MissingPermission")
    fun post(ctx: Context, id: Int, n: android.app.Notification) {
        if (canPost(ctx)) NotificationManagerCompat.from(ctx).notify(id, n)
    }
}

/** Alarm fired: show "starts soon" with Start / Mark done actions. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val blockId = intent.getLongExtra(ReminderScheduler.EXTRA_BLOCK, -1)
        val epoch = intent.getLongExtra(ReminderScheduler.EXTRA_EPOCH, LocalDate.now().toEpochDay())
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
        if (blockId < 0) return
        val code = ReminderScheduler.requestCode(blockId, epoch)
        val done = PendingIntent.getBroadcast(
            context, code,
            Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.DONE)
                .putExtra(ReminderScheduler.EXTRA_BLOCK, blockId).putExtra(ReminderScheduler.EXTRA_EPOCH, epoch),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val start = Notify.openDay(context, epoch, code)
        val n = NotificationCompat.Builder(context, Channels.REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Block starting soon" })
            .setContentText("Starts soon")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(start)
            .setAutoCancel(true)
            .addAction(0, "Start", start)
            .addAction(0, "Mark done", done)
            .build()
        Notify.post(context, code, n)
    }

    companion object { const val ACTION = "app.ironweb.REMINDER" }
}

/** "Mark done" from a reminder. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DONE) return
        val blockId = intent.getLongExtra(ReminderScheduler.EXTRA_BLOCK, -1)
        val epoch = intent.getLongExtra(ReminderScheduler.EXTRA_EPOCH, -1)
        if (blockId < 0 || epoch < 0) return
        val repo = (context.applicationContext as IronwebApp).container.repository
        val pr = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.setCompleted(blockId, LocalDate.ofEpochDay(epoch), true)
            } catch (_: IllegalArgumentException) {
                // block deleted or date no longer editable: just dismiss
            } finally {
                NotificationManagerCompat.from(context).cancel(ReminderScheduler.requestCode(blockId, epoch))
                pr.finish()
            }
        }
    }

    companion object { const val DONE = "app.ironweb.DONE" }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as IronwebApp
        app.container.reminderRescheduler.rescheduleAll()
        Workers.enqueueAll(context, app.container)
    }
}
