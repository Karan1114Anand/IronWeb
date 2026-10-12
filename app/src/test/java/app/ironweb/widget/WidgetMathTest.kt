package app.ironweb.widget

import app.ironweb.data.QuestState
import app.ironweb.domain.Quest
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetMathTest {
    @Test fun upcomingText() = assertEquals("in 25 min", WidgetMath.remainingText(inProgress = false, minutes = 25))
    @Test fun inProgressText() = assertEquals("ends in 40 min", WidgetMath.remainingText(inProgress = true, minutes = 40))
    @Test fun hoursText() = assertEquals("in 1 h 5 min", WidgetMath.remainingText(inProgress = false, minutes = 65))
    @Test fun wholeHoursText() = assertEquals("ends in 2 h", WidgetMath.remainingText(inProgress = true, minutes = 120))
    @Test fun questProgressEmpty() = assertEquals("0/0", WidgetMath.questProgress(emptyList<QuestState>()))
}
