package app.ironweb.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.ironweb.domain.Category

private val LightScheme = lightColorScheme(
    primary = TemperBlue,
    onPrimary = Color.White,
    background = FrostSteel,
    onBackground = Iron,
    surface = Color.White,
    onSurface = Iron,
)

private val DarkScheme = darkColorScheme(
    primary = TemperBlueLight,
    onPrimary = Iron,
    background = Iron,
    onBackground = OnIronText,
    surface = MillSteel,
    onSurface = OnIronText,
)

/** Light and dark follow the system; dynamic color is intentionally not used. */
@Composable
fun IronwebTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = IronwebTypography,
        shapes = IronwebShapes,
        content = content,
    )
}

fun Category.color(): Color = when (this) {
    Category.STUDY -> Temper.Violet
    Category.WORK -> Temper.Blue
    Category.HEALTH -> Verdigris
    Category.PERSONAL -> Temper.Straw
}
