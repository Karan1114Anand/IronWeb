package app.ironweb.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

val Iron = Color(0xFF12161B)
val MillSteel = Color(0xFF1E252D)
val FrostSteel = Color(0xFFEEF1F4)
val TemperBlue = Color(0xFF3F6FB5)
val TemperBlueLight = Color(0xFF8FB1E6)
val Verdigris = Color(0xFF2E9A8C)
val OnIronText = Color(0xFFE6EAEE)

/** Steel tempering scale: heated steel passes straw, bronze, violet, blue as it hardens. */
object Temper {
    val Straw = Color(0xFFD8B65A)
    val Bronze = Color(0xFFB7793B)
    val Violet = Color(0xFF7E5BA8)
    val Blue = Color(0xFF3F6FB5)

    private val stops = listOf(0f to Straw, 0.33f to Bronze, 0.66f to Violet, 1f to Blue)

    /** Linear interpolation Straw(0.0) -> Bronze(0.33) -> Violet(0.66) -> Blue(1.0); input is clamped to 0..1. */
    fun at(fraction: Float): Color {
        val f = fraction.coerceIn(0f, 1f)
        for (i in 1 until stops.size) {
            val (f1, c1) = stops[i]
            if (f <= f1) {
                val (f0, c0) = stops[i - 1]
                return lerp(c0, c1, (f - f0) / (f1 - f0))
            }
        }
        return Blue
    }
}
