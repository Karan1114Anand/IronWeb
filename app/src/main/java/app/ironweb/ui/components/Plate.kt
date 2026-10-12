package app.ironweb.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ironweb.data.BlockItem
import app.ironweb.domain.Category
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import app.ironweb.ui.theme.Temper
import app.ironweb.ui.theme.color

private val EdgeWidth = 6.dp

/**
 * A block as a steel plate: one chamfered corner, a category-colored left edge that is tempered
 * (filled straw to blue, top to bottom) in 160ms when the block is done, and a check on the right.
 */
@Composable
fun Plate(
    block: BlockItem,
    is24h: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLinks: (() -> Unit)? = null,
) {
    val b = block.block
    val done = block.completed
    val temper by animateFloatAsState(if (done) 1f else 0f, completionSpec(), label = "temper")
    val categoryColor = b.category.color()
    val outline = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = PlateShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, outline, PlateShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 72.dp)
                .temperEdge(categoryColor, temper),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClickLabel = "Open block", onClick = onClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = buildString {
                            append(b.title).append(", ")
                            append(TimeFormat.spokenRange(b.startMinute, b.endMinute, is24h)).append(", ")
                            append(categoryName(b.category))
                            if (block.overlapping) append(", overlaps another block")
                            if (done) append(", done")
                        }
                    }
                    .padding(start = EdgeWidth + 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        TimeFormat.range(b.startMinute, b.endMinute, is24h),
                        style = NumeralStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (block.overlapping) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            IronIcons.Warning,
                            contentDescription = "Overlaps another block",
                            tint = Temper.Bronze,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    b.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${categoryName(b.category)}, ${TimeFormat.duration(b.durationMinutes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (block.links.isNotEmpty()) LinkCountChip(block.links.size, b.title, onOpenLinks)
            CheckControl(
                checked = done,
                progress = temper,
                label = b.title,
                onToggle = onToggle,
            )
        }
    }
}

/** Link icon over the count; a 48dp button opening the block's links when [onOpen] is set. */
@Composable
private fun LinkCountChip(count: Int, title: String, onOpen: (() -> Unit)?) {
    val label = if (count == 1) "1 link" else "$count links"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(48.dp, 56.dp)
            .then(
                if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open links", onClick = onOpen)
                else Modifier,
            )
            .semantics(mergeDescendants = true) { contentDescription = if (onOpen != null) "$label of $title" else label },
    ) {
        Icon(IronIcons.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(count.toString(), style = NumeralStyle.copy(fontSize = 12.sp, lineHeight = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The plate's left edge: category color, tempered straw to blue (top to bottom) as [temper] goes 0..1. */
internal fun Modifier.temperEdge(categoryColor: Color, temper: Float): Modifier = drawBehind {
    val w = EdgeWidth.toPx()
    drawRect(categoryColor, size = Size(w, size.height))
    if (temper > 0f) {
        drawRect(
            Brush.verticalGradient(
                listOf(Temper.Straw, Temper.Bronze, Temper.Violet, Temper.Blue),
                startY = 0f,
                endY = size.height,
            ),
            size = Size(w, size.height * temper),
        )
    }
}

internal val PlateEdgeWidth = EdgeWidth

/**
 * 48dp+ touch target around a 26dp chamfered box; the check stroke draws itself as [progress] goes 0..1.
 * When disabled the box is dashed and [disabledReason] is appended to the spoken label.
 */
@Composable
internal fun CheckControl(
    checked: Boolean,
    progress: Float,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledReason: String? = null,
    touchSize: Dp = 56.dp,
) {
    val outline = if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
    val fill = MaterialTheme.colorScheme.primary
    val onFill = MaterialTheme.colorScheme.onPrimary
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(end = 4.dp)
            .size(touchSize)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics {
                contentDescription = if (enabled || disabledReason == null) "Mark $label done" else "Mark $label done. $disabledReason"
                stateDescription = if (checked) "Done" else "Not done"
            },
    ) {
        Canvas(Modifier.size(26.dp)) {
            val s = size.width
            val cut = s * 0.28f
            val box = Path().apply {
                moveTo(0f, 0f); lineTo(s - cut, 0f); lineTo(s, cut); lineTo(s, s); lineTo(0f, s); close()
            }
            if (progress > 0f) drawPath(box, fill.copy(alpha = progress))
            drawPath(
                box,
                if (progress > 0f) fill else outline,
                style = Stroke(
                    1.75.dp.toPx(),
                    join = StrokeJoin.Round,
                    pathEffect = if (enabled) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                ),
            )
            if (progress > 0f) {
                val check = Path().apply {
                    moveTo(s * 0.24f, s * 0.53f); lineTo(s * 0.43f, s * 0.71f); lineTo(s * 0.77f, s * 0.33f)
                }
                val measure = PathMeasure().apply { setPath(check, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * progress, partial, true)
                drawPath(partial, onFill, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

fun categoryName(c: Category): String = when (c) {
    Category.STUDY -> "Study"
    Category.WORK -> "Work"
    Category.HEALTH -> "Health"
    Category.PERSONAL -> "Personal"
}
