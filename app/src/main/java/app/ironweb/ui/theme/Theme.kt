package app.ironweb.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.ironweb.domain.Category

// Every neutral role is pinned to a steel grey so no Material baseline purple leaks into containers.
private val LightScheme = lightColorScheme(
    primary = TemperBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E2F3),
    onPrimaryContainer = Iron,
    secondary = Color(0xFF4D5865),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E2F3),
    onSecondaryContainer = Iron,
    background = FrostSteel,
    onBackground = Iron,
    surface = Color.White,
    onSurface = Iron,
    surfaceVariant = Color(0xFFDDE2E7),
    onSurfaceVariant = Color(0xFF4D5865),
    surfaceTint = Color.Transparent,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFD9DEE3),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F8F9),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE6EAEE),
    surfaceContainerHighest = Color(0xFFDDE2E7),
    outline = Color(0xFF85909C),
    outlineVariant = Color(0xFFD3D9DF),
)

private val DarkScheme = darkColorScheme(
    primary = TemperBlueLight,
    onPrimary = Iron,
    primaryContainer = Color(0xFF2A3A52),
    onPrimaryContainer = OnIronText,
    secondary = Color(0xFFA7B1BC),
    onSecondary = Iron,
    secondaryContainer = Color(0xFF2A3A52),
    onSecondaryContainer = OnIronText,
    background = Iron,
    onBackground = OnIronText,
    surface = MillSteel,
    onSurface = OnIronText,
    surfaceVariant = Color(0xFF2A333D),
    onSurfaceVariant = Color(0xFFA7B1BC),
    surfaceTint = Color.Transparent,
    surfaceBright = Color(0xFF2A333D),
    surfaceDim = Iron,
    surfaceContainerLowest = Color(0xFF0D1014),
    surfaceContainerLow = Color(0xFF171C22),
    surfaceContainer = Color(0xFF181E25),
    surfaceContainerHigh = Color(0xFF252D36),
    surfaceContainerHighest = Color(0xFF2E3741),
    outline = Color(0xFF6C7782),
    outlineVariant = Color(0xFF323B46),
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
