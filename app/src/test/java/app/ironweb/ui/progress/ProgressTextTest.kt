package app.ironweb.ui.progress

import app.ironweb.domain.BadgeKey
import app.ironweb.domain.Levels
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class ProgressTextTest {
    @Test fun badgeNames() {
        assertEquals("First block", ProgressText.badgeName(BadgeKey.FIRST_BLOCK))
        assertEquals("Seven-day streak", ProgressText.badgeName(BadgeKey.STREAK_7))
        assertEquals("Thirty-block week", ProgressText.badgeName(BadgeKey.WEEK_30_BLOCKS))
        assertEquals("Ten videos", ProgressText.badgeName(BadgeKey.VIDEOS_10))
    }

    @Test fun badgeHints() {
        assertEquals("Complete your first block", ProgressText.badgeHint(BadgeKey.FIRST_BLOCK))
        assertEquals("Reach a 7-day streak", ProgressText.badgeHint(BadgeKey.STREAK_7))
        assertEquals("Complete 30 blocks in one week", ProgressText.badgeHint(BadgeKey.WEEK_30_BLOCKS))
        assertEquals("Finish 10 videos", ProgressText.badgeHint(BadgeKey.VIDEOS_10))
    }

    @Test fun snackbarText() = assertEquals("Badge unlocked: First block", ProgressText.unlockedMessage(BadgeKey.FIRST_BLOCK))

    @Test fun xpToNextTitleAtStart() {
        assertEquals("100 XP to Apprentice", ProgressText.toNextTitle(Levels.info(0)))
    }

    @Test fun xpToNextTitleMidLevel() {
        // Level 1 needs 100; level 2 needs 283. 150 XP = 50 into level 2, so 233 left.
        assertEquals("233 XP to Journeyman", ProgressText.toNextTitle(Levels.info(150)))
    }

    @Test fun maxTitleHasNoNext() {
        val total = (1 until 7).sumOf { Levels.xpToAdvance(it) }
        assertEquals("Highest title reached", ProgressText.toNextTitle(Levels.info(total)))
        assertEquals("Highest title reached", ProgressText.toNextTitle(Levels.info(total + 5000)))
    }

    @Test fun unlockDate() {
        assertEquals("Unlocked 12 Oct 2026", ProgressText.unlockedOn(LocalDate.of(2026, 10, 12), Locale.UK))
    }

    @Test fun streakLabels() {
        assertEquals("No streak yet", ProgressText.streak(0))
        assertEquals("1 day", ProgressText.streak(1))
        assertEquals("12 days", ProgressText.streak(12))
    }
}
