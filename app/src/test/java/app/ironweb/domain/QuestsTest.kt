package app.ironweb.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestsTest {
    private val day = LocalDate.of(2026, 10, 12)

    private fun occ(id: Long, category: Category = Category.WORK, minutes: Int = 30): Occurrence {
        val start = 60 * (id.toInt() % 20)
        return Occurrence(
            Block(id, "b$id", start, start + minutes, category, Recurrence.once(day)),
            day,
        )
    }

    private fun snap(scheduled: List<Occurrence>, done: Set<Long> = emptySet(), videos: Int = 0) =
        DaySnapshot(scheduled, done, videos)

    @Test fun zeroBlocksYieldsNoQuests() = assertEquals(emptyList<Quest>(), Quests.generate(emptyList(), 0))

    @Test fun oneBlockYieldsFullDayAndStreak() = assertEquals(
        listOf(Quest(QuestType.FULL_DAY, 100), Quest(QuestType.KEEP_STREAK, 1)),
        Quests.generate(listOf(occ(1)), 0),
    )

    @Test fun richDayTakesFirstThreeByPriority() {
        val blocks = listOf(
            occ(1, Category.STUDY, 60), occ(2, Category.STUDY, 90), occ(3, Category.HEALTH),
            occ(4), occ(5),
        )
        assertEquals(
            listOf(Quest(QuestType.COMPLETE_BLOCKS, 3), Quest(QuestType.STUDY_MINUTES, 120), Quest(QuestType.FINISH_VIDEO, 1)),
            Quests.generate(blocks, 1),
        )
    }

    @Test fun twoPlainBlocks() = assertEquals(
        listOf(Quest(QuestType.COMPLETE_BLOCKS, 2), Quest(QuestType.FULL_DAY, 100), Quest(QuestType.KEEP_STREAK, 1)),
        Quests.generate(listOf(occ(1), occ(2)), 0),
    )

    @Test fun studyFortyFiveMinutesTargetsThirty() = assertEquals(
        listOf(Quest(QuestType.STUDY_MINUTES, 30), Quest(QuestType.FULL_DAY, 100), Quest(QuestType.KEEP_STREAK, 1)),
        Quests.generate(listOf(occ(1, Category.STUDY, 45)), 0),
    )

    @Test fun studyUnderThirtyMinutesHasNoStudyQuest() =
        assertFalse(Quests.generate(listOf(occ(1, Category.STUDY, 20)), 0).any { it.type == QuestType.STUDY_MINUTES })

    @Test fun healthBlockQuestAppears() = assertEquals(
        listOf(Quest(QuestType.HEALTH_BLOCK, 1), Quest(QuestType.FULL_DAY, 100), Quest(QuestType.KEEP_STREAK, 1)),
        Quests.generate(listOf(occ(1, Category.HEALTH)), 0),
    )

    @Test fun progressCompleteBlocksCountsCompleted() {
        val s = snap(listOf(occ(1), occ(2), occ(3)), setOf(1, 3))
        assertEquals(2, Quests.progress(Quest(QuestType.COMPLETE_BLOCKS, 3), s))
    }

    @Test fun progressIgnoresCompletedIdsNotScheduled() {
        val s = snap(listOf(occ(1), occ(2)), setOf(1, 99))
        assertEquals(1, Quests.progress(Quest(QuestType.COMPLETE_BLOCKS, 2), s))
    }

    @Test fun progressStudySumsCompletedStudyDurations() {
        val s = snap(listOf(occ(1, Category.STUDY, 45), occ(2, Category.STUDY, 60), occ(3, Category.WORK, 90)), setOf(1, 3))
        assertEquals(45, Quests.progress(Quest(QuestType.STUDY_MINUTES, 90), s))
    }

    @Test fun progressVideoIsVideosFinishedToday() =
        assertEquals(2, Quests.progress(Quest(QuestType.FINISH_VIDEO, 1), snap(listOf(occ(1)), videos = 2)))

    @Test fun progressHealthCountsCompletedHealthBlocks() {
        val s = snap(listOf(occ(1, Category.HEALTH), occ(2)), setOf(2))
        assertEquals(0, Quests.progress(Quest(QuestType.HEALTH_BLOCK, 1), s))
        assertEquals(1, Quests.progress(Quest(QuestType.HEALTH_BLOCK, 1), snap(s.scheduled, setOf(1))))
    }

    @Test fun progressFullDayIsRoundedPercent() {
        val s = snap(listOf(occ(1), occ(2), occ(3)), setOf(1))
        assertEquals(33, Quests.progress(Quest(QuestType.FULL_DAY, 100), s))
    }

    @Test fun progressFullDayWithNothingScheduledIsZero() =
        assertEquals(0, Quests.progress(Quest(QuestType.FULL_DAY, 100), snap(emptyList(), setOf(1))))

    @Test fun progressKeepStreakCapsAtOne() {
        val q = Quest(QuestType.KEEP_STREAK, 1)
        val blocks = listOf(occ(1), occ(2))
        assertEquals(0, Quests.progress(q, snap(blocks)))
        assertEquals(1, Quests.progress(q, snap(blocks, setOf(1, 2))))
    }

    @Test fun isDoneWhenTargetMet() {
        val q = Quest(QuestType.COMPLETE_BLOCKS, 2)
        val blocks = listOf(occ(1), occ(2))
        assertFalse(Quests.isDone(q, snap(blocks, setOf(1))))
        assertTrue(Quests.isDone(q, snap(blocks, setOf(1, 2))))
    }

    @Test fun allDoneFalseForEmptyList() = assertFalse(Quests.allDone(emptyList(), snap(emptyList())))

    @Test fun allDoneFalseWhenOneIncomplete() {
        val blocks = listOf(occ(1))
        val quests = Quests.generate(blocks, 0)
        assertFalse(Quests.allDone(quests, snap(blocks)))
    }

    @Test fun allDoneTrueWhenEveryQuestMet() {
        val blocks = listOf(occ(1), occ(2))
        val quests = Quests.generate(blocks, 0)
        assertTrue(Quests.allDone(quests, snap(blocks, setOf(1, 2))))
    }

    @Test fun allDoneBonusIsFifty() = assertEquals(50, Quests.ALL_DONE_BONUS_XP)
}
