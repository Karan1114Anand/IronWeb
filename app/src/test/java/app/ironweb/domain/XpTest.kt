package app.ironweb.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class XpTest {
    private val ones = Category.values().associateWith { 1.0 }

    @Test fun dayPercentZeroScheduledIsZero() = assertEquals(0.0, Xp.dayPercent(DayProgress(0, 0)), 1e-9)
    @Test fun dayPercentHalf() = assertEquals(0.5, Xp.dayPercent(DayProgress(4, 2)), 1e-9)
    @Test fun dayPercentClampedToOne() = assertEquals(1.0, Xp.dayPercent(DayProgress(2, 5)), 1e-9)

    @Test fun dayXpTwoOfFour() = assertEquals(50, Xp.dayXp(4, listOf(Category.WORK, Category.WORK), ones))
    @Test fun dayXpAllFour() = assertEquals(100, Xp.dayXp(4, List(4) { Category.WORK }, ones))
    @Test fun dayXpNothingScheduled() = assertEquals(0, Xp.dayXp(0, emptyList(), ones))
    @Test fun dayXpStudyMultiplier() =
        assertEquals(30, Xp.dayXp(4, listOf(Category.STUDY), mapOf(Category.STUDY to 1.2)))
    @Test fun dayXpMissingMultiplierDefaultsToOne() =
        assertEquals(25, Xp.dayXp(4, listOf(Category.HEALTH), emptyMap()))

    @Test fun weeklyAverageSkipsEmptyDays() =
        assertEquals(0.75, Xp.weeklyAverage(listOf(DayProgress(4, 4), DayProgress(0, 0), DayProgress(2, 1))), 1e-9)
    @Test fun weeklyAverageAllEmptyIsZero() =
        assertEquals(0.0, Xp.weeklyAverage(listOf(DayProgress(0, 0), DayProgress(0, 0))), 1e-9)
    @Test fun weeklyAverageNoDaysIsZero() = assertEquals(0.0, Xp.weeklyAverage(emptyList()), 1e-9)

    @Test fun weeklyBonusEighty() = assertEquals(56, Xp.weeklyBonus(0.8))
    @Test fun weeklyBonusZero() = assertEquals(0, Xp.weeklyBonus(0.0))
    @Test fun weeklyBonusCustomMax() = assertEquals(100, Xp.weeklyBonus(1.0, 100))
    @Test fun weeklyBonusClampsAboveOne() = assertEquals(70, Xp.weeklyBonus(1.5))
    @Test fun weeklyBonusClampsBelowZero() = assertEquals(0, Xp.weeklyBonus(-0.5))
}
