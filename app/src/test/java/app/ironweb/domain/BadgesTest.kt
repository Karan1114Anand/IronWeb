package app.ironweb.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgesTest {
    private val zero = BadgeStats(0, 0, 0, 0)

    @Test fun zeroStatsEarnNothing() = assertEquals(emptySet<BadgeKey>(), Badges.earned(zero))
    @Test fun firstBlock() = assertEquals(setOf(BadgeKey.FIRST_BLOCK), Badges.earned(zero.copy(totalCompleted = 1)))
    @Test fun streakSixNone() = assertEquals(emptySet<BadgeKey>(), Badges.earned(zero.copy(bestStreak = 6)))
    @Test fun streakSeven() = assertEquals(setOf(BadgeKey.STREAK_7), Badges.earned(zero.copy(bestStreak = 7)))
    @Test fun week29None() = assertEquals(emptySet<BadgeKey>(), Badges.earned(zero.copy(maxCompletedInOneWeek = 29)))
    @Test fun week30() = assertEquals(setOf(BadgeKey.WEEK_30_BLOCKS), Badges.earned(zero.copy(maxCompletedInOneWeek = 30)))
    @Test fun videos9None() = assertEquals(emptySet<BadgeKey>(), Badges.earned(zero.copy(videosFinished = 9)))
    @Test fun videos10() = assertEquals(setOf(BadgeKey.VIDEOS_10), Badges.earned(zero.copy(videosFinished = 10)))

    @Test fun newlyUnlockedExcludesHeld() {
        val s = BadgeStats(5, 7, 0, 0)
        assertEquals(setOf(BadgeKey.STREAK_7), Badges.newlyUnlocked(s, setOf(BadgeKey.FIRST_BLOCK)))
    }

    @Test fun newlyUnlockedEmptyWhenAllHeld() {
        val s = BadgeStats(5, 7, 0, 0)
        assertEquals(emptySet<BadgeKey>(), Badges.newlyUnlocked(s, setOf(BadgeKey.FIRST_BLOCK, BadgeKey.STREAK_7)))
    }
}
