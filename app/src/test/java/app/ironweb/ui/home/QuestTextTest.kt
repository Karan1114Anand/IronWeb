package app.ironweb.ui.home

import app.ironweb.data.QuestState
import app.ironweb.domain.Quest
import app.ironweb.domain.QuestType
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestTextTest {
    private fun s(type: QuestType, target: Int, progress: Int) = QuestState(Quest(type, target), progress, progress >= target)

    @Test fun completeBlocks() {
        val q = s(QuestType.COMPLETE_BLOCKS, 3, 1)
        assertEquals("Complete 3 blocks", QuestText.title(q.quest))
        assertEquals("1 of 3", QuestText.progress(q))
    }

    @Test fun progressIsCappedAtTarget() = assertEquals("3 of 3", QuestText.progress(s(QuestType.COMPLETE_BLOCKS, 3, 5)))

    @Test fun studyMinutes() {
        val q = s(QuestType.STUDY_MINUTES, 90, 45)
        assertEquals("Study for 1 h 30 min", QuestText.title(q.quest))
        assertEquals("45 of 90 min", QuestText.progress(q))
    }

    @Test fun finishVideo() = assertEquals("Finish one video", QuestText.title(Quest(QuestType.FINISH_VIDEO, 1)))
    @Test fun healthBlock() = assertEquals("Complete a health block", QuestText.title(Quest(QuestType.HEALTH_BLOCK, 1)))

    @Test fun fullDay() {
        val q = s(QuestType.FULL_DAY, 100, 60)
        assertEquals("Finish every block today", QuestText.title(q.quest))
        assertEquals("60%", QuestText.progress(q))
    }

    @Test fun keepStreak() {
        assertEquals("Keep your streak going", QuestText.title(Quest(QuestType.KEEP_STREAK, 1)))
        assertEquals("0 of 1", QuestText.progress(s(QuestType.KEEP_STREAK, 1, 0)))
    }

    @Test fun singleBlockUsesSingular() = assertEquals("Complete 1 block", QuestText.title(Quest(QuestType.COMPLETE_BLOCKS, 1)))

    @Test fun nextLabelInProgress() = assertEquals("In progress, 35 min left", QuestText.nextLabel(true, 35))
    @Test fun nextLabelUpcoming() = assertEquals("Starts in 1 h 5 min", QuestText.nextLabel(false, 65))
}
