package app.ironweb.widget

import app.ironweb.data.QuestState
import app.ironweb.ui.TimeFormat

/** Pure text helpers for the widgets (next-block selection itself lives in ui/home/NextBlock). */
object WidgetMath {
    const val EMPTY = "No blocks left today"

    fun remainingText(inProgress: Boolean, minutes: Int): String {
        val span = TimeFormat.duration(minutes)
        return if (inProgress) "ends in $span" else "in $span"
    }

    fun questProgress(quests: List<QuestState>): String = "${quests.count { it.done }}/${quests.size}"
}
