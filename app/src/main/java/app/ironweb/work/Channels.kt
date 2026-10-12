package app.ironweb.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object Channels {
    const val REMINDERS = "reminders"
    const val DAILY_SUMMARY = "daily_summary"
    const val STREAK = "streak"

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(REMINDERS, "Block reminders", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(DAILY_SUMMARY, "Daily summary", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(STREAK, "Streak at risk", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }
}
