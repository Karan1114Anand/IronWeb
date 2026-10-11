package app.ironweb.domain

enum class BadgeKey { FIRST_BLOCK, STREAK_7, WEEK_30_BLOCKS, VIDEOS_10 }

data class BadgeStats(
    val totalCompleted: Int,
    val bestStreak: Int,
    val maxCompletedInOneWeek: Int,
    val videosFinished: Int,
)

object Badges {
    fun earned(s: BadgeStats): Set<BadgeKey> = buildSet {
        if (s.totalCompleted >= 1) add(BadgeKey.FIRST_BLOCK)
        if (s.bestStreak >= 7) add(BadgeKey.STREAK_7)
        if (s.maxCompletedInOneWeek >= 30) add(BadgeKey.WEEK_30_BLOCKS)
        if (s.videosFinished >= 10) add(BadgeKey.VIDEOS_10)
    }

    fun newlyUnlocked(s: BadgeStats, alreadyUnlocked: Set<BadgeKey>): Set<BadgeKey> = earned(s) - alreadyUnlocked
}
