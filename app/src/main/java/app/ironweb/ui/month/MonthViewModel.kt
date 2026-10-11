package app.ironweb.ui.month

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.DayState
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.DayProgress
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
import java.time.YearMonth

data class MonthCell(val date: LocalDate, val progress: DayProgress)

data class MonthUiState(
    val month: YearMonth,
    val today: LocalDate,
    val weekStart: DayOfWeek,
    /** Whole weeks; null cells fall outside [month]. */
    val cells: List<MonthCell?>,
    val loading: Boolean = false,
) {
    val scheduled: Int get() = cells.sumOf { it?.progress?.scheduled ?: 0 }
    val completed: Int get() = cells.sumOf { it?.progress?.completed ?: 0 }
    val isCurrentMonth: Boolean get() = month == YearMonth.from(today)

    companion object {
        fun loading(month: YearMonth, weekStart: DayOfWeek, today: LocalDate = LocalDate.now()) = MonthUiState(
            month, today, weekStart,
            CalendarMath.monthGrid(month, weekStart).map { d -> d?.let { MonthCell(it, DayProgress(0, 0)) } },
            loading = true,
        )

        fun from(month: YearMonth, days: List<DayState>, today: LocalDate, weekStart: DayOfWeek): MonthUiState {
            val byDate = days.associateBy { it.date }
            return MonthUiState(
                month, today, weekStart,
                CalendarMath.monthGrid(month, weekStart).map { d ->
                    d?.let { MonthCell(it, byDate[it]?.progress ?: DayProgress(0, 0)) }
                },
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())

    fun setMonth(value: YearMonth) {
        month.value = value
    }

    val state: StateFlow<MonthUiState> = combine(month, settings) { m, s -> m to s }
        .flatMapLatest { (m, s) ->
            repo.observeRange(m.atDay(1), m.atEndOfMonth()).map { MonthUiState.from(m, it, LocalDate.now(), s.weekStart) }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthUiState.loading(YearMonth.now(), DayOfWeek.MONDAY))
}
