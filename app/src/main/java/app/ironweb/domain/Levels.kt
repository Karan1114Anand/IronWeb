package app.ironweb.domain

import kotlin.math.pow
import kotlin.math.roundToInt

data class LevelInfo(val level: Int, val title: String, val xpIntoLevel: Int, val xpForNext: Int) {
    val fraction: Float get() = if (xpForNext == 0) 0f else xpIntoLevel.toFloat() / xpForNext
}

object Levels {
    val titles = listOf("Initiate", "Apprentice", "Journeyman", "Adept", "Veteran", "Master", "Ironweaver")

    fun xpToAdvance(level: Int): Int = (100.0 * level.toDouble().pow(1.5)).roundToInt()

    fun info(totalXp: Int): LevelInfo {
        var level = 1
        var rest = maxOf(0, totalXp)
        while (rest >= xpToAdvance(level)) {
            rest -= xpToAdvance(level)
            level++
        }
        return LevelInfo(level, titles[minOf(level, titles.size) - 1], rest, xpToAdvance(level))
    }
}
