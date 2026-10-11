package app.ironweb.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ironweb.ui.theme.Temper

/**
 * A strip of steel being tempered: the fill runs straw -> bronze -> violet -> blue up to [fraction],
 * so a fuller bar is also a bluer bar. The end is chamfered to echo the plates' chamfer.
 */
@Composable
fun TemperBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val f = fraction.coerceIn(0f, 1f)
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(f, 0f..1f) },
    ) {
        val cut = size.height * 0.6f
        drawPath(slanted(Size(size.width, size.height), cut), track)
        if (f <= 0f) return@Canvas
        val w = maxOf(size.width * f, cut * 2)
        val steps = 8
        val colors = (0..steps).map { Temper.at(f * it / steps) }
        drawPath(
            slanted(Size(w, size.height), cut),
            Brush.horizontalGradient(colors, startX = 0f, endX = w),
        )
    }
}

/** Parallelogram-ish strip: square start, chamfered top-right corner. */
private fun slanted(s: Size, cut: Float) = Path().apply {
    moveTo(0f, 0f)
    lineTo(s.width - cut, 0f)
    lineTo(s.width, cut.coerceAtMost(s.height))
    lineTo(s.width, s.height)
    lineTo(0f, s.height)
    close()
}
