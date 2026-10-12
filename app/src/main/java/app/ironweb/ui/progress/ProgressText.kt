package app.ironweb.ui.progress

import app.ironweb.domain.BadgeKey
import app.ironweb.domain.LevelInfo
import app.ironweb.domain.Levels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** User-facing copy for the Progress screen, kept free of Android types so it is unit-testable. */
object ProgressText {
    fun badgeName(key: BadgeKey): String = when (key) {
        BadgeKey.FIRST_BLOCK -> "First block"
        BadgeKey.STREAK_7 -> "Seven-day streak"
        BadgeKey.WEEK_30_BLOCKS -> "Thirty-block week"
        BadgeKey.VIDEOS_10 -> "Ten videos"
    }

    /** What unlocks the badge; shown on locked badges. */
    fun badgeHint(key: BadgeKey): String = when (key) {
        BadgeKey.FIRST_BLOCK -> "Complete your first block"
        BadgeKey.STREAK_7 -> "Reach a 7-day streak"
        BadgeKey.WEEK_30_BLOCKS -> "Complete 30 blocks in one week"
        BadgeKey.VIDEOS_10 -> "Finish 10 videos"
    }

    fun unlockedMessage(key: BadgeKey) = "Badge unlocked: ${badgeName(key)}"

    /** "233 XP to Journeyman", or a closing line once the last title is held. */
    fun toNextTitle(level: LevelInfo): String {
        if (level.level >= Levels.titles.size) return "Highest title reached"
        val left = (level.xpForNext - level.xpIntoLevel).coerceAtLeast(0)
        return "$left XP to ${Levels.titles[level.level]}"
    }

    fun unlockedOn(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        "Unlocked " + date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))

    fun streak(days: Int): String = when (days) {
        0 -> "No streak yet"
        1 -> "1 day"
        else -> "$days days"
    }
}
