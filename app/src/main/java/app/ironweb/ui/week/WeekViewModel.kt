package app.ironweb.ui.week

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.BlockItem
import app.ironweb.data.DayState
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.DayProgress
import app.ironweb.domain.Xp
import app.ironweb.ui.CalendarMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate

data class WeekDayUi(
    val date: LocalDate,
    /** Sorted by start time. */
    val items: List<BlockItem>,
    val progress: DayProgress,
) {
    val plannedMinutes: Int get() = CalendarMath.plannedMinutes(items)
}

data class WeekUiState(
    val days: List<WeekDayUi>,
    val today: LocalDate,
    val is24h: Boolean,
    /** Mean completion of the days that have blocks; empty days are left out. */
    val average: Double,
    val loading: Boolean = false,
) {
    val isCurrentWeek: Boolean get() = days.any { it.date == today }

    companion object {
        fun loading(anchor: LocalDate, weekStart: DayOfWeek, today: LocalDate = LocalDate.now()) = WeekUiState(
            CalendarMath.weekDays(anchor, weekStart).map { WeekDayUi(it, emptyList(), DayProgress(0, 0)) },
            today, is24h = true, average = 0.0, loading = true,
        )

        fun from(days: List<DayState>, today: LocalDate, is24h: Boolean) = WeekUiState(
            days = days.map { d ->
                WeekDayUi(d.date, d.items.sortedWith(compareBy({ it.block.startMinute }, { it.block.endMinute })), d.progress)
            },
            today = today,
            is24h = is24h,
            average = Xp.weeklyAverage(days.map { it.progress }),
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeekViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
) : ViewModel() {
    private val anchor = MutableStateFlow(LocalDate.now())

    /** Any date inside the week to show. */
    fun setAnchor(date: LocalDate) {
        anchor.value = date
    }

    val state: StateFlow<WeekUiState> = combine(anchor, settings) { a, s -> a to s }
        .flatMapLatest { (a, s) ->
            val week = CalendarMath.weekDays(a, s.weekStart)
            repo.observeRange(week.first(), week.last()).map { WeekUiState.from(it, LocalDate.now(), s.use24h) }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekUiState.loading(LocalDate.now(), DayOfWeek.MONDAY))
}
