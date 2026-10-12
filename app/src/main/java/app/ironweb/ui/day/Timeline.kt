package app.ironweb.ui.day

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.ironweb.data.BlockItem
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.components.CheckControl
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.PlateEdgeWidth
import app.ironweb.ui.components.categoryName
import app.ironweb.ui.components.completionSpec
import app.ironweb.ui.components.temperEdge
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import app.ironweb.ui.theme.Temper
import app.ironweb.ui.theme.color
import kotlin.math.abs

const val FIRST_HOUR = 5
const val LAST_HOUR = 24
private const val FIRST_MINUTE = FIRST_HOUR * 60
val HourHeight = 96.dp
private val TrackTop = 14.dp
private val TrackBottom = 28.dp
private val MinPlateHeight = 48.dp
private val ColumnGap = 4.dp
private val TrackEnd = 12.dp
const val FUTURE_DAY_REASON = "Can't complete a future day"

/** Height of the scrollable timeline content (5:00 to 24:00). */
val TimelineHeight: Dp = TrackTop + HourHeight * (LAST_HOUR - FIRST_HOUR) + TrackBottom

/** Scroll offset (px) that puts [minute] near the top of the viewport. */
fun timelineOffsetPx(minute: Int, density: Float): Int =
    (((minute - FIRST_MINUTE).coerceAtLeast(0) * HourHeight.value / 60f) * density).toInt()

private fun minuteToY(minute: Int): Dp = TrackTop + HourHeight * ((minute - FIRST_MINUTE) / 60f)

private data class DragPreview(val blockId: Long, val start: Int)

/**
 * The day as plates on an hour grid from 5:00 to 24:00. Plain data in, callbacks out (no repository).
 * Tap a plate to open it, tap an empty hour to add, long-press for the block menu, or long-press and
 * drag vertically to move: the move snaps to 15 minutes and [onMove] fires only on release.
 */
@Composable
fun Timeline(
    items: List<BlockItem>,
    is24h: Boolean,
    onToggle: (Long) -> Unit,
    onOpen: (Long) -> Unit,
    onMove: (blockId: Long, newStart: Int, newEnd: Int) -> Unit,
    modifier: Modifier = Modifier,
    nowMinute: Int? = null,
    canComplete: Boolean = true,
    selectedId: Long? = null,
    onDuplicate: (Long) -> Unit = {},
    onDelete: (Long) -> Unit = {},
    onReschedule: (Long) -> Unit = {},
    onOpenLinks: (Long) -> Unit = {},
    onAddAt: (minute: Int) -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(),
    haptics: Boolean = true,
) {
    val pxPerMinute = with(LocalDensity.current) { HourHeight.toPx() } / 60f
    val gutter = if (is24h) 52.dp else 60.dp
    val slots = remember(items) { OverlapLayout.columns(items.map { it.block }) }
    var preview by remember { mutableStateOf<DragPreview?>(null) }

    Box(
        modifier
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(TimelineHeight),
        ) {
            val trackWidth = (maxWidth - gutter - TrackEnd).coerceAtLeast(48.dp)
            HourGrid(gutter, is24h, nowMinute, preview?.start, pxPerMinute, onAddAt)
            items.forEach { item ->
                val b = item.block
                val slot = slots[b.id] ?: ColumnSlot(0, 1)
                val colWidth = trackWidth / slot.count
                val top = minuteToY(maxOf(b.startMinute, FIRST_MINUTE))
                val bottom = minuteToY(maxOf(b.endMinute, FIRST_MINUTE))
                key(b.id) {
                    TimelinePlate(
                        item = item,
                        is24h = is24h,
                        x = gutter + colWidth * slot.index,
                        y = top,
                        width = colWidth - if (slot.count > 1) ColumnGap else 0.dp,
                        height = maxOf(bottom - top, MinPlateHeight),
                        pxPerMinute = pxPerMinute,
                        canComplete = canComplete,
                        haptics = haptics,
                        selected = b.id == selectedId,
                        onToggle = { onToggle(b.id) },
                        onOpen = { onOpen(b.id) },
                        onMove = { s, e -> onMove(b.id, s, e) },
                        onPreview = { start -> preview = start?.let { DragPreview(b.id, it) } },
                        onDuplicate = { onDuplicate(b.id) },
                        onDelete = { onDelete(b.id) },
                        onReschedule = { onReschedule(b.id) },
                        onOpenLinks = { onOpenLinks(b.id) },
                    )
                }
            }
        }
    }
}

private fun hourLabel(hour: Int, is24h: Boolean): String {
    if (is24h) return "${hour.toString().padStart(2, '0')}:00"
    val h24 = hour % 24
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    return "$h12 ${if (h24 < 12) "AM" else "PM"}"
}

/** Hour rules and labels, the current-time marker and the drag target guide. Tapping an hour adds a block there. */
@Composable
private fun HourGrid(
    gutter: Dp,
    is24h: Boolean,
    nowMinute: Int?,
    dragStart: Int?,
    pxPerMinute: Float,
    onAddAt: (Int) -> Unit,
) {
    val rule = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val trackTopPx = with(density) { TrackTop.toPx() }
    val addAt by rememberUpdatedState(onAddAt)
    val showNow = nowMinute != null && nowMinute in FIRST_MINUTE..1440

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(pxPerMinute) {
                detectTapGestures { pos ->
                    val minute = FIRST_MINUTE + ((pos.y - trackTopPx) / pxPerMinute).toInt()
                    addAt(((minute / 60) * 60).coerceIn(0, 23 * 60))
                }
            },
    ) {
        val left = gutter.toPx()
        val hourPx = HourHeight.toPx()
        for (h in 0..(LAST_HOUR - FIRST_HOUR)) {
            val y = trackTopPx + h * hourPx
            drawLine(rule, Offset(left - 6.dp.toPx(), y), Offset(size.width, y), 1.dp.toPx())
            if (h < LAST_HOUR - FIRST_HOUR) {
                val half = y + hourPx / 2
                drawLine(
                    rule.copy(alpha = 0.55f), Offset(left, half), Offset(size.width, half), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())),
                )
            }
        }
        if (showNow) {
            val y = trackTopPx + (nowMinute!! - FIRST_MINUTE) * pxPerMinute
            drawLine(primary, Offset(left - 4.dp.toPx(), y), Offset(size.width, y), 2.dp.toPx())
            drawCircle(primary, 4.dp.toPx(), Offset(left - 4.dp.toPx(), y))
        }
        if (dragStart != null) {
            val y = trackTopPx + (maxOf(dragStart, FIRST_MINUTE) - FIRST_MINUTE) * pxPerMinute
            drawLine(
                primary, Offset(left, y), Offset(size.width, y), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
    }

    val labelStyle = NumeralStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
    for (hour in FIRST_HOUR..LAST_HOUR) {
        val near = { m: Int? -> m != null && abs(m - hour * 60) < 14 }
        if ((showNow && near(nowMinute)) || near(dragStart)) continue
        Text(
            hourLabel(hour, is24h),
            style = labelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier
                .offset(y = minuteToY(hour * 60) - 8.dp)
                .width(gutter - 10.dp)
                .clearAndSetSemantics { },
        )
    }
    if (showNow) GutterPill(TimeFormat.format(nowMinute!!, is24h), nowMinute, gutter, filled = true, contentDescription = "Now")
    if (dragStart != null) GutterPill(TimeFormat.format(dragStart, is24h), dragStart, gutter, filled = false, contentDescription = null)
}

@Composable
private fun GutterPill(text: String, minute: Int, gutter: Dp, filled: Boolean, contentDescription: String?) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .offset(y = minuteToY(maxOf(minute, FIRST_MINUTE)) - 9.dp)
            .width(gutter - 2.dp)
            .height(18.dp)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = "$contentDescription, $text" } else Modifier.clearAndSetSemantics { }),
    ) {
        Text(
            text,
            style = NumeralStyle.copy(fontSize = 11.sp, lineHeight = 14.sp),
            color = if (filled) MaterialTheme.colorScheme.onPrimary else primary,
            maxLines = 1,
            modifier = Modifier
                .background(if (filled) primary else MaterialTheme.colorScheme.surface, PlateShape)
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun TimelinePlate(
    item: BlockItem,
    is24h: Boolean,
    x: Dp,
    y: Dp,
    width: Dp,
    height: Dp,
    pxPerMinute: Float,
    canComplete: Boolean,
    haptics: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onPreview: (Int?) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onReschedule: () -> Unit,
    onOpenLinks: () -> Unit,
) {
    val b = item.block
    val done = item.completed
    val temper by animateFloatAsState(if (done) 1f else 0f, completionSpec(), label = "temper")
    var menu by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val target = if (dragging) DragMath.snap(b.startMinute, dragPx, pxPerMinute, b.durationMinutes) else null
    val haptic = LocalHapticFeedback.current
    val latestHaptics by rememberUpdatedState(haptics)
    val latest by rememberUpdatedState(Triple(onOpen, onMove, onPreview))
    val block by rememberUpdatedState(b)

    val compact = height < 80.dp
    val startsEarlier = b.startMinute < FIRST_MINUTE
    val shownStart = target?.start ?: b.startMinute
    val shownEnd = target?.end ?: b.endMinute
    val colors = MaterialTheme.colorScheme

    Box(
        Modifier
            .offset(x, y)
            .size(width, height)
            .zIndex(if (dragging) 2f else if (selected) 1f else 0f)
            .graphicsLayer {
                translationY = if (target != null) (target.start - b.startMinute) * pxPerMinute else 0f
            },
    ) {
        Surface(
            shape = PlateShape,
            color = if (selected) colors.surfaceContainerHigh else colors.surface,
            border = when {
                dragging -> BorderStroke(2.dp, colors.primary)
                selected -> BorderStroke(1.5.dp, colors.primary)
                else -> BorderStroke(1.dp, colors.outlineVariant)
            },
            shadowElevation = if (dragging) 8.dp else 0.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxSize()
                    .temperEdge(b.category.color(), temper)
                    .then(
                        if (startsEarlier) Modifier.drawEarlierEdge(colors.outline) else Modifier,
                    ),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(pxPerMinute) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val slop = viewConfiguration.touchSlop
                                // Phase 1: a tap, a scroll (cancel) or a long press.
                                var outcome = 0 // 0 = long press, 1 = tap, 2 = cancelled
                                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val c = event.changes.firstOrNull { it.id == down.id }
                                        if (c == null || c.isConsumed) { outcome = 2; break }
                                        if (!c.pressed) { c.consume(); outcome = 1; break }
                                        if ((c.position - down.position).getDistance() > slop) { outcome = 2; break }
                                    }
                                }
                                if (outcome == 1) latest.first()
                                if (outcome != 0) return@awaitEachGesture
                                // Phase 2: long press. Menu vs move is decided by the gesture: release
                                // without travelling past touch slop opens the menu; a real drag moves by
                                // whole 15-minute steps; a cancel (synthetic, already consumed) does nothing.
                                if (latestHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                var released = false
                                var travelled = false
                                try {
                                    dragPx = 0f
                                    dragging = true
                                    latest.third(block.startMinute)
                                    var totalPx = 0f
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val c = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!c.pressed) {
                                            // A real release arrives unconsumed; ACTION_CANCEL arrives consumed.
                                            released = !c.isConsumed
                                            c.consume()
                                            break
                                        }
                                        totalPx += c.positionChange().y
                                        if (abs(totalPx) > slop) travelled = true
                                        dragPx = totalPx
                                        c.consume()
                                        latest.third(DragMath.snap(block.startMinute, totalPx, pxPerMinute, block.durationMinutes).start)
                                    }
                                    if (released) {
                                        val t = DragMath.snap(block.startMinute, totalPx, pxPerMinute, block.durationMinutes)
                                        when {
                                            !travelled -> menu = true
                                            t.start != block.startMinute -> latest.second(t.start, t.end)
                                        }
                                    }
                                } finally {
                                    dragging = false
                                    dragPx = 0f
                                    latest.third(null)
                                }
                            }
                        }
                        .semantics(mergeDescendants = true) {
                            contentDescription = buildString {
                                append(b.title).append(", ")
                                append(TimeFormat.spokenRange(b.startMinute, b.endMinute, is24h)).append(", ")
                                append(categoryName(b.category))
                                if (startsEarlier) append(", starts before ${TimeFormat.format(FIRST_MINUTE, is24h)}")
                                if (item.overlapping) append(", overlaps another block")
                                if (done) append(", done")
                            }
                            onClick("Open block") { onOpen(); true }
                            onLongClick("Block options") { menu = true; true }
                            customActions = listOf(
                                CustomAccessibilityAction("Change time") { onReschedule(); true },
                                CustomAccessibilityAction("Move 15 minutes earlier") {
                                    val t = DragMath.snap(b.startMinute, -15 * pxPerMinute, pxPerMinute, b.durationMinutes)
                                    if (t.start != b.startMinute) onMove(t.start, t.end)
                                    true
                                },
                                CustomAccessibilityAction("Move 15 minutes later") {
                                    val t = DragMath.snap(b.startMinute, 15 * pxPerMinute, pxPerMinute, b.durationMinutes)
                                    if (t.start != b.startMinute) onMove(t.start, t.end)
                                    true
                                },
                                CustomAccessibilityAction("Duplicate") { onDuplicate(); true },
                                *(if (item.links.isNotEmpty()) arrayOf(CustomAccessibilityAction("Open links") { onOpenLinks(); true }) else emptyArray()),
                                CustomAccessibilityAction("Delete") { onDelete(); true },
                            )
                        }
                        .padding(
                            start = PlateEdgeWidth + 10.dp,
                            top = if (compact) 5.dp else 10.dp,
                            end = 2.dp,
                            bottom = 4.dp,
                        ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (startsEarlier && !dragging) {
                            Icon(
                                IronIcons.Earlier,
                                contentDescription = "Starts before ${TimeFormat.format(FIRST_MINUTE, is24h)}",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            // Narrow columns show the start only; the full range is in the description.
                            if (width < 168.dp && !dragging) TimeFormat.format(shownStart, is24h)
                            else TimeFormat.range(shownStart, shownEnd, is24h),
                            style = NumeralStyle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            color = if (dragging) colors.primary else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.overlapping) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                IronIcons.Warning,
                                contentDescription = "Overlaps another block",
                                tint = Temper.Bronze,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    val titleLines = if (compact) 1 else ((height.value - 56f) / 21f).toInt().coerceIn(1, 3)
                    Text(
                        b.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 19.sp),
                        color = if (done) colors.onSurfaceVariant else colors.onSurface,
                        maxLines = titleLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!compact && height >= 96.dp) {
                        Text(
                            buildString {
                                append(categoryName(b.category)).append(", ").append(TimeFormat.duration(b.durationMinutes))
                                if (item.links.isNotEmpty()) {
                                    append(", ").append(item.links.size).append(if (item.links.size == 1) " link" else " links")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CheckControl(
                    checked = done,
                    progress = temper,
                    label = b.title,
                    onToggle = onToggle,
                    enabled = canComplete,
                    disabledReason = FUTURE_DAY_REASON,
                    touchSize = 48.dp,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            MenuRow("Edit", IronIcons.Edit) { menu = false; onOpen() }
            if (item.links.isNotEmpty()) {
                MenuRow(if (item.links.size == 1) "Open link" else "Open ${item.links.size} links", IronIcons.Link) { menu = false; onOpenLinks() }
            }
            MenuRow("Change time", IronIcons.Clock) { menu = false; onReschedule() }
            MenuRow("Duplicate", IronIcons.Copy) { menu = false; onDuplicate() }
            MenuRow("Delete", IronIcons.Trash) { menu = false; onDelete() }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}

/** A dashed top edge: the block continues above the visible 5:00 start. */
private fun Modifier.drawEarlierEdge(color: Color): Modifier = drawBehind {
    drawLine(
        color, Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
    )
}
