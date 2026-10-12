package app.ironweb

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.ironweb.data.LinkDraft
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Debug builds only. `adb shell am start -n app.ironweb/.MainActivity --ez seed true` fills an empty
 * database with a sample day (overlap, links, a completed block) and a few days of streak history.
 */
object DebugHooks {
    fun onLaunch(activity: ComponentActivity, intent: Intent?) {
        if (intent?.getBooleanExtra("seed", false) != true) return
        val repo = (activity.application as IronwebApp).container.repository
        val db = (activity.application as IronwebApp).container.db
        activity.lifecycleScope.launch {
            if (db.blockDao().all().isNotEmpty()) return@launch
            val today = LocalDate.now()
            val weekAgo = minOf(today.withDayOfMonth(1), today.minusDays(13))
            fun block(title: String, start: Int, end: Int, c: Category, r: Recurrence) = Block(0, title, start, end, c, r)
            val run = repo.saveBlock(block("Morning run", 7 * 60, 7 * 60 + 45, Category.HEALTH, Recurrence(RecurrenceType.WEEKDAYS, weekAgo)), emptyList())
            val algebra = repo.saveBlock(
                block("Linear algebra lecture 7", 9 * 60, 10 * 60 + 30, Category.STUDY, Recurrence(RecurrenceType.WEEKDAYS, weekAgo)),
                listOf(
                    LinkDraft(url = "https://www.youtube.com/watch?v=ZK3O402wf1c", title = "Lecture 7"),
                    LinkDraft(url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
                    LinkDraft(url = "https://youtu.be/xxxxxxxxxx0", title = "Removed video"),
                    LinkDraft(url = "khanacademy.org/math/linear-algebra"),
                    LinkDraft(url = "javascript:alert(1)", title = "Imported link"),
                ),
            )
            repo.saveBlock(block("Reply to supervisor", 10 * 60 + 15, 10 * 60 + 45, Category.WORK, Recurrence.once(today)), emptyList())
            repo.saveBlock(
                block("Write thesis chapter on load paths in welded joints", 13 * 60, 15 * 60, Category.STUDY, Recurrence.once(today)),
                listOf(LinkDraft(url = "https://example.org/notes", title = "Notes")),
            )
            repo.saveBlock(block("Call grandma", 18 * 60 + 30, 19 * 60 + 15, Category.PERSONAL, Recurrence.once(today)), emptyList())
            // History across the month and the previous week: some days empty (weekends), partial or fully done.
            val gym = repo.saveBlock(block("Gym session", 17 * 60, 18 * 60 + 30, Category.HEALTH, Recurrence(RecurrenceType.WEEKLY, weekAgo.plusDays(5))), emptyList())
            val lecture = repo.saveBlock(block("Statics problem set", 20 * 60, 21 * 60, Category.STUDY, Recurrence(RecurrenceType.WEEKLY, weekAgo.plusDays(1))), emptyList())
            suspend fun done(id: Long, day: LocalDate) {
                runCatching { repo.setCompleted(id, day, true) } // blocks that do not occur that day are skipped
            }
            var d = weekAgo
            while (d.isBefore(today)) {
                when (d.dayOfMonth % 4) {
                    0 -> {}
                    1 -> done(run, d)
                    2 -> listOf(run, algebra, gym, lecture).forEach { done(it, d) }
                    else -> listOf(run, algebra).forEach { done(it, d) }
                }
                d = d.plusDays(1)
            }
            repo.setCompleted(run, today, true)
            repo.ensureQuests(today)
        }
    }
}
