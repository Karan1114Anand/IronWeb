package app.ironweb.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ironweb.ui.DayIndicator
import app.ironweb.ui.theme.Temper

/**
 * Completion mark for one day, readable by shape alone: an empty ring (nothing done), a half-filled
 * disc (some done) or a solid disc (all done). Filled parts use the tempering color for [percent].
 * Decorative: callers put the spoken description on the surrounding control.
 */
@Composable
fun DayMark(indicator: DayIndicator, percent: Float, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    val ring = MaterialTheme.colorScheme.outline
    val tempered = Temper.at(percent)
    Canvas(modifier.size(size)) {
        val stroke = 1.75.dp.toPx()
        val inset = stroke / 2
        val d = Size(this.size.width - stroke, this.size.height - stroke)
        when (indicator) {
            DayIndicator.EMPTY ->
                drawCircle(ring, radius = d.width / 2, style = Stroke(stroke))
            DayIndicator.PARTIAL -> {
                drawArc(tempered, 90f, 180f, useCenter = true, topLeft = Offset(inset, inset), size = d)
                drawCircle(tempered, radius = d.width / 2, style = Stroke(stroke))
            }
            DayIndicator.FILLED -> drawCircle(tempered, radius = this.size.width / 2)
        }
    }
}
