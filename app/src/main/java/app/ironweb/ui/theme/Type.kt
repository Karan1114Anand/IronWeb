package app.ironweb.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.ironweb.R

@OptIn(ExperimentalTextApi::class)
private fun archivo(width: Float, weight: Int) = FontFamily(
    Font(
        R.font.archivo,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.width(width),
            FontVariation.weight(weight),
        ),
    ),
)

/** Condensed bold: headings and numerals. */
val ArchivoHeading = archivo(width = 80f, weight = 700)

/** Normal width regular: body text. */
val ArchivoBody = archivo(width = 100f, weight = 400)

/** Tabular numerals for times and counters; the only styles that set "tnum". Size comes from the caller. */
val NumeralStyle = TextStyle(
    fontFamily = ArchivoHeading,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum",
)

private fun heading(size: Int, line: Int) = TextStyle(
    fontFamily = ArchivoHeading,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = line.sp,
)

private fun body(size: Int, line: Int) = TextStyle(
    fontFamily = ArchivoBody,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = line.sp,
)

val IronwebTypography = Typography(
    displayLarge = heading(57, 64),
    displayMedium = heading(45, 52),
    displaySmall = heading(36, 44),
    headlineLarge = heading(32, 40),
    headlineMedium = heading(28, 36),
    headlineSmall = heading(24, 32),
    titleLarge = heading(22, 28),
    titleMedium = heading(16, 24),
    titleSmall = heading(14, 20),
    bodyLarge = body(16, 24),
    bodyMedium = body(14, 20),
    bodySmall = body(12, 16),
    labelLarge = body(14, 20).copy(fontWeight = FontWeight.Medium),
    labelMedium = body(12, 16).copy(fontWeight = FontWeight.Medium),
    labelSmall = body(11, 16).copy(fontWeight = FontWeight.Medium),
)
