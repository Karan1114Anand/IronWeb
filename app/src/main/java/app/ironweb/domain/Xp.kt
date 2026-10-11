package app.ironweb.domain

import kotlin.math.roundToInt

data class DayProgress(val scheduled: Int, val completed: Int)

object Xp {
    const val DAY_XP = 100.0

    fun dayPercent(p: DayProgress): Double =
        if (p.scheduled <= 0) 0.0 else (p.completed.toDouble() / p.scheduled).coerceIn(0.0, 1.0)

    fun dayXp(scheduled: Int, completedCategories: List<Category>, multipliers: Map<Category, Double>): Int {
        if (scheduled <= 0) return 0
        val per = DAY_XP / scheduled
        return completedCategories.take(scheduled).sumOf { per * (multipliers[it] ?: 1.0) }.roundToInt()
    }

    fun weeklyAverage(days: List<DayProgress>): Double {
        val active = days.filter { it.scheduled > 0 }
        return if (active.isEmpty()) 0.0 else active.map(::dayPercent).average()
    }

    fun weeklyBonus(average: Double, maxBonus: Int = 70): Int =
        (maxBonus * average.coerceIn(0.0, 1.0)).roundToInt()
}
