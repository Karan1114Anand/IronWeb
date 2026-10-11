package app.ironweb.domain

import kotlin.math.roundToInt

enum class QuestType { COMPLETE_BLOCKS, STUDY_MINUTES, FINISH_VIDEO, HEALTH_BLOCK, FULL_DAY, KEEP_STREAK }

data class Quest(val type: QuestType, val target: Int)

data class DaySnapshot(
    val scheduled: List<Occurrence>,
    val completedBlockIds: Set<Long>,
    val videosFinishedToday: Int,
)

object Quests {
    const val ALL_DONE_BONUS_XP = 50
    private const val MAX_QUESTS = 3

    fun generate(scheduled: List<Occurrence>, videoLinkCount: Int): List<Quest> {
        val n = scheduled.size
        if (n == 0) return emptyList()
        val studyMinutes = scheduled.filter { it.block.category == Category.STUDY }.sumOf { it.block.durationMinutes }
        val hasHealth = scheduled.any { it.block.category == Category.HEALTH }
        return buildList {
            if (n >= 2) add(Quest(QuestType.COMPLETE_BLOCKS, minOf(3, n)))
            if (studyMinutes >= 30) add(Quest(QuestType.STUDY_MINUTES, minOf(120, studyMinutes / 30 * 30)))
            if (videoLinkCount >= 1) add(Quest(QuestType.FINISH_VIDEO, 1))
            if (hasHealth) add(Quest(QuestType.HEALTH_BLOCK, 1))
            add(Quest(QuestType.FULL_DAY, 100))
            add(Quest(QuestType.KEEP_STREAK, 1))
        }.take(MAX_QUESTS)
    }

    fun progress(q: Quest, s: DaySnapshot): Int {
        val done = s.scheduled.filter { it.block.id in s.completedBlockIds }
        return when (q.type) {
            QuestType.COMPLETE_BLOCKS -> done.size
            QuestType.STUDY_MINUTES -> done.filter { it.block.category == Category.STUDY }.sumOf { it.block.durationMinutes }
            QuestType.FINISH_VIDEO -> s.videosFinishedToday
            QuestType.HEALTH_BLOCK -> done.count { it.block.category == Category.HEALTH }
            QuestType.FULL_DAY -> (Xp.dayPercent(DayProgress(s.scheduled.size, done.size)) * 100).roundToInt()
            QuestType.KEEP_STREAK -> minOf(1, done.size)
        }
    }

    fun isDone(q: Quest, s: DaySnapshot): Boolean = progress(q, s) >= q.target

    fun allDone(quests: List<Quest>, s: DaySnapshot): Boolean =
        quests.isNotEmpty() && quests.all { isDone(it, s) }
}
