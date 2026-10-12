package app.ironweb

/**
 * Hook for re-arming alarms after reminder, summary or streak-check settings change (or a backup is
 * restored). Task 17 provides the real implementation through [AppContainer.reminderRescheduler].
 */
fun interface ReminderRescheduler {
    fun rescheduleAll()
}
