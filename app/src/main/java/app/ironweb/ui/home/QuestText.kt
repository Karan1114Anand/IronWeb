package app.ironweb.ui.home

import app.ironweb.data.QuestState
import app.ironweb.domain.Quest
import app.ironweb.domain.QuestType
import app.ironweb.ui.TimeFormat

/** Plain-language copy for quests and the "next" line. */
object QuestText {
    fun title(q: Quest): String = when (q.type) {
        QuestType.COMPLETE_BLOCKS -> if (q.target == 1) "Complete 1 block" else "Complete ${q.target} blocks"
        QuestType.STUDY_MINUTES -> "Study for ${TimeFormat.duration(q.target)}"
        QuestType.FINISH_VIDEO -> "Finish one video"
        QuestType.HEALTH_BLOCK -> "Complete a health block"
        QuestType.FULL_DAY -> "Finish every block today"
        QuestType.KEEP_STREAK -> "Keep your streak going"
    }

    fun progress(s: QuestState): String {
        val p = minOf(s.progress, s.quest.target)
        return when (s.quest.type) {
            QuestType.STUDY_MINUTES -> "$p of ${s.quest.target} min"
            QuestType.FULL_DAY -> "$p%"
            else -> "$p of ${s.quest.target}"
        }
    }

    fun nextLabel(inProgress: Boolean, minutes: Int): String =
        if (inProgress) "In progress, ${TimeFormat.duration(minutes)} left" else "Starts in ${TimeFormat.duration(minutes)}"
}
