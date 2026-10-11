package app.ironweb.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.data.BlockItem
import app.ironweb.domain.Xp
import app.ironweb.ui.CalendarMath
import app.ironweb.ui.DayIndicator
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.components.DayMark
import app.ironweb.ui.components.PeriodNav
import app.ironweb.ui.components.TemperBar
import app.ironweb.ui.components.categoryName
import app.ironweb.ui.components.temperEdge
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val Gutter = 16.dp
private val ScrollColumnWidth = 120.dp
private val MinFitColumnWidth = 96.dp

@Composable
fun WeekScreen(
    vm: WeekViewModel,
    onOpenDay: (epochDay: Long) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Survives rotation and process death; the ViewModel is told whenever it changes.
    var anchorEpoch by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    LaunchedEffect(anchorEpoch) { vm.setAnchor(LocalDate.ofEpochDay(anchorEpoch)) }
    val first = state.days.first().date
    WeekContent(
        state = state,
        contentPadding = contentPadding,
        onPrevious = { anchorEpoch = first.minusDays(7).toEpochDay() },
        onNext = { anchorEpoch = first.plusDays(7).toEpochDay() },
        onThisWeek = { anchorEpoch = LocalDate.now().toEpochDay() },
        onOpenDay = onOpenDay,
    )
}

@Composable
fun WeekContent(
    state: WeekUiState,
    contentPadding: PaddingValues,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
    onOpenDay: (epochDay: Long) -> Unit,
) {
    val dir = LocalLayoutDirection.current
    Box(
        Modifier
            .fillMaxSize()
            .padding(
                start = contentPadding.calculateStartPadding(dir),
                end = contentPadding.calculateEndPadding(dir),
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 1200.dp).fillMaxSize()) {
            WeekGrid(state, onOpenDay, Modifier.weight(1f)) { WeekHeader(state, onPrevious, onNext, onThisWeek) }
        }
    }
}

internal fun weekLabel(days: List<WeekDayUi>): String {
    val a = days.first().date
    val b = days.last().date
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    return if (a.year != b.year) "${a.format(fmt)} ${a.year} – ${b.format(fmt)} ${b.year}"
    else if (a.month != b.month) "${a.format(fmt)} – ${b.format(fmt)} ${b.year}"
    else "${a.dayOfMonth}–${b.format(fmt)} ${b.year}"
}

@Composable
private fun WeekHeader(state: WeekUiState, onPrevious: () -> Unit, onNext: () -> Unit, onThisWeek: () -> Unit) {
    val pct = (state.average * 100).roundToInt()
    Column(Modifier.padding(horizontal = Gutter).padding(top = 8.dp, bottom = 12.dp)) {
        PeriodNav(
            label = weekLabel(state.days),
            previousLabel = "Previous week",
            nextLabel = "Next week",
            jumpLabel = "This week",
            onPrevious = onPrevious,
            onNext = onNext,
            onJump = onThisWeek,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(top = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Weekly average $pct percent" },
        ) {
            Text("Weekly average", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f)) { TemperBar(state.average.toFloat()) }
            Text("$pct%", style = NumeralStyle.copy(fontSize = 18.sp), color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            "Days without blocks are not counted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Weekday rules and the today tint, drawn once by the parent row so columns can simply wrap their content. */
private fun Modifier.columnBackdrop(rule: Color, todayIndex: Int, tint: Color) = drawBehind {
    val w = size.width / 7
    if (todayIndex >= 0) drawRect(tint, Offset(w * todayIndex, 0f), Size(w, size.height))
    for (i in 1..7) drawLine(rule, Offset(w * i - 0.5f, 0f), Offset(w * i - 0.5f, size.height), strokeWidth = 1f)
}

/**
 * Everything scrolls vertically (title, average, blocks); only the weekday header row is pinned.
 * Both rows share one horizontal scroll state when the seven columns do not fit.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeekGrid(
    state: WeekUiState,
    onOpenDay: (Long) -> Unit,
    modifier: Modifier,
    top: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fit = maxWidth / 7 >= MinFitColumnWidth
        val viewport = maxHeight
        val hScroll = rememberScrollState()
        val todayIndex = state.days.indexOfFirst { it.date == state.today }
        val rule = MaterialTheme.colorScheme.outlineVariant
        val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        val rowModifier = if (fit) Modifier.fillMaxWidth() else Modifier.horizontalScroll(hScroll)
        // Wider columns at large font scales so words are not split across lines.
        val scrollWidth = ScrollColumnWidth * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
        val colWidth: RowScope.() -> Modifier = {
            if (fit) Modifier.weight(1f) else Modifier.width(scrollWidth)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "top") {
                top()
                HorizontalDivider(color = rule)
            }
            stickyHeader(key = "days") {
                Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                    Row(rowModifier.columnBackdrop(rule, todayIndex, tint)) {
                        state.days.forEach { day -> DayHeader(day, state, onOpenDay, colWidth()) }
                    }
                    HorizontalDivider(color = rule)
                }
            }
            item(key = "blocks") {
                Row(rowModifier.heightIn(min = viewport / 2).columnBackdrop(rule, todayIndex, tint)) {
                    state.days.forEach { day -> DayColumn(day, state, onOpenDay, colWidth()) }
                }
            }
        }
    }
}

private fun dayName(date: LocalDate, style: TextStyle) =
    date.dayOfWeek.getDisplayName(style, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

private val SpokenDate = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())

@Composable
private fun DayHeader(day: WeekDayUi, state: WeekUiState, onOpenDay: (Long) -> Unit, modifier: Modifier) {
    val today = day.date == state.today
    val indicator = CalendarMath.indicatorFor(day.progress)
    val spoken = buildString {
        append(dayName(day.date, TextStyle.FULL)).append(' ').append(day.date.format(SpokenDate))
        if (today) append(", today")
        append(": ").append(CalendarMath.formatHours(day.plannedMinutes)).append(" planned, ")
        append(if (day.progress.scheduled == 0) "no blocks" else "${day.progress.completed} of ${day.progress.scheduled} done")
    }
    Column(
        modifier
            .clickable(onClickLabel = "Open day") { onOpenDay(day.date.toEpochDay()) }
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .heightIn(min = 48.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            dayName(day.date, TextStyle.SHORT),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        if (today) {
            Surface(
                shape = androidx.compose.foundation.shape.CutCornerShape(topEnd = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.offset(x = (-8).dp),
            ) {
                Text(
                    day.date.dayOfMonth.toString(),
                    style = NumeralStyle.copy(fontSize = 20.sp, lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
                )
            }
        } else {
            Text(
                day.date.dayOfMonth.toString(),
                style = NumeralStyle.copy(fontSize = 20.sp, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Text(
                CalendarMath.formatHours(day.plannedMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            DayMark(indicator, Xp.dayPercent(day.progress).toFloat(), size = 14.dp)
        }
    }
}

@Composable
private fun DayColumn(day: WeekDayUi, state: WeekUiState, onOpenDay: (Long) -> Unit, modifier: Modifier) {
    val today = day.date == state.today
    Column(
        modifier
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (day.items.isEmpty()) {
            Text(
                "No blocks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(4.dp),
            )
        }
        day.items.forEach { item -> BlockChip(item, state.is24h) { onOpenDay(day.date.toEpochDay()) } }
    }
}

/** A mini plate: category edge (tempered when done), start time and title. */
@Composable
private fun BlockChip(item: BlockItem, is24h: Boolean, onClick: () -> Unit) {
    val b = item.block
    val shape = androidx.compose.foundation.shape.CutCornerShape(topEnd = 8.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = "Open day", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append(b.title).append(", ").append(TimeFormat.spokenRange(b.startMinute, b.endMinute, is24h))
                    append(", ").append(categoryName(b.category))
                    if (item.completed) append(", done")
                }
            },
    ) {
        Column(
            Modifier
                .temperEdge(b.category.color(), if (item.completed) 1f else 0f)
                .padding(start = 6.dp + 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Text(
                TimeFormat.format(b.startMinute, is24h),
                style = NumeralStyle.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                b.title,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
                color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
