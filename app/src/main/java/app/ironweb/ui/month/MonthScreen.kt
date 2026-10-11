package app.ironweb.ui.month

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.domain.Xp
import app.ironweb.ui.CalendarMath
import app.ironweb.ui.DayIndicator
import app.ironweb.ui.components.DayMark
import app.ironweb.ui.components.PeriodNav
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Narrow so seven cells are each at least 48dp wide at 360dp. */
private val Gutter = 10.dp

@Composable
fun MonthScreen(
    vm: MonthViewModel,
    onOpenDay: (epochDay: Long) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // First day of the visible month as an epoch day: survives rotation and process death.
    var monthEpoch by rememberSaveable { mutableLongStateOf(YearMonth.now().atDay(1).toEpochDay()) }
    val month = YearMonth.from(LocalDate.ofEpochDay(monthEpoch))
    LaunchedEffect(monthEpoch) { vm.setMonth(month) }
    MonthContent(
        state = state,
        contentPadding = contentPadding,
        onPrevious = { monthEpoch = month.minusMonths(1).atDay(1).toEpochDay() },
        onNext = { monthEpoch = month.plusMonths(1).atDay(1).toEpochDay() },
        onThisMonth = { monthEpoch = YearMonth.now().atDay(1).toEpochDay() },
        onOpenDay = onOpenDay,
    )
}

private val SpokenDate: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())

/** "12 October: 3 of 5 done". Today is named last so the leading words stay stable. */
fun monthCellDescription(cell: MonthCell, today: LocalDate): String = buildString {
    append(cell.date.format(SpokenDate)).append(": ")
    val p = cell.progress
    append(if (p.scheduled == 0) "no blocks" else "${p.completed} of ${p.scheduled} done")
    if (cell.date == today) append(", today")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthContent(
    state: MonthUiState,
    contentPadding: PaddingValues,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisMonth: () -> Unit,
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
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Gutter)
                .padding(top = 8.dp, bottom = 24.dp),
        ) {
            val title = state.month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault()))
                .replaceFirstChar { it.titlecase(Locale.getDefault()) }
            PeriodNav(
                label = title,
                previousLabel = "Previous month",
                nextLabel = "Next month",
                jumpLabel = "This month",
                onPrevious = onPrevious,
                onNext = onNext,
                onJump = onThisMonth,
            )
            Text(
                if (state.scheduled == 0) "No blocks this month" else "${state.completed} of ${state.scheduled} blocks done",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            )
            WeekdayHeader(state.weekStart)
            state.cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { cell ->
                        Box(Modifier.weight(1f)) {
                            if (cell != null) DayCell(cell, state.today, onOpenDay)
                        }
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Legend(DayIndicator.EMPTY, 0f, "None done")
                Legend(DayIndicator.PARTIAL, 0.5f, "Some done")
                Legend(DayIndicator.FILLED, 1f, "All done")
            }
        }
    }
}

@Composable
private fun Legend(indicator: DayIndicator, percent: Float, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayMark(indicator, percent, size = 16.dp)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Weekday names in [Settings.weekStart] order. Large font scales switch to one-letter names so 7 columns fit. */
@Composable
private fun WeekdayHeader(weekStart: DayOfWeek) {
    val narrow = LocalDensity.current.fontScale > 1.3f
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        for (i in 0 until 7) {
            val day = weekStart.plus(i.toLong())
            val locale = Locale.getDefault()
            Text(
                day.getDisplayName(if (narrow) TextStyle.NARROW else TextStyle.SHORT, locale)
                    .replaceFirstChar { it.titlecase(locale) },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
            )
        }
    }
}

@Composable
private fun DayCell(cell: MonthCell, today: LocalDate, onOpenDay: (Long) -> Unit) {
    val isToday = cell.date == today
    val indicator = CalendarMath.indicatorFor(cell.progress)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = "Open day") { onOpenDay(cell.date.toEpochDay()) }
            .clearAndSetSemantics { contentDescription = monthCellDescription(cell, today) }
            .padding(vertical = 4.dp),
    ) {
        if (isToday) {
            Surface(shape = androidx.compose.foundation.shape.CutCornerShape(topEnd = 6.dp), color = MaterialTheme.colorScheme.primary) {
                Text(
                    cell.date.dayOfMonth.toString(),
                    style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        } else {
            Text(
                cell.date.dayOfMonth.toString(),
                style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        DayMark(indicator, Xp.dayPercent(cell.progress).toFloat(), size = 18.dp)
    }
}
