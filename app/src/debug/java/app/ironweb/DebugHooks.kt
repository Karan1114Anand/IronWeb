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
            val weekAgo = today.minusDays(6)
            fun block(title: String, start: Int, end: Int, c: Category, r: Recurrence) = Block(0, title, start, end, c, r)
            val run = repo.saveBlock(block("Morning run", 7 * 60, 7 * 60 + 45, Category.HEALTH, Recurrence(RecurrenceType.DAILY, weekAgo)), emptyList())
            repo.saveBlock(
                block("Linear algebra lecture 7", 9 * 60, 10 * 60 + 30, Category.STUDY, Recurrence(RecurrenceType.WEEKDAYS, weekAgo)),
                listOf(LinkDraft(url = "https://www.youtube.com/watch?v=ZK3O402wf1c", title = "Lecture 7")),
            )
            repo.saveBlock(block("Reply to supervisor", 10 * 60 + 15, 10 * 60 + 45, Category.WORK, Recurrence.once(today)), emptyList())
            repo.saveBlock(
                block("Write thesis chapter on load paths in welded joints", 13 * 60, 15 * 60, Category.STUDY, Recurrence.once(today)),
                listOf(LinkDraft(url = "https://example.org/notes", title = "Notes")),
            )
            repo.saveBlock(block("Call grandma", 18 * 60 + 30, 19 * 60 + 15, Category.PERSONAL, Recurrence.once(today)), emptyList())
            for (d in 4 downTo 1) repo.setCompleted(run, today.minusDays(d.toLong()), true)
            repo.setCompleted(run, today, true)
            repo.ensureQuests(today)
        }
    }
}
