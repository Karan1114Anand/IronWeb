package app.ironweb.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.BlockItem
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.DayProgress
import app.ironweb.ui.home.minuteTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class DayUiState(
    val date: LocalDate,
    val today: LocalDate,
    val items: List<BlockItem>,
    val progress: DayProgress,
    val is24h: Boolean,
    val haptics: Boolean,
    val sound: Boolean = false,
    /** Minute of day when [date] is today, else null (no current-time marker). */
    val nowMinute: Int?,
    val loading: Boolean = false,
) {
    val isToday: Boolean get() = date == today
    val isFuture: Boolean get() = date.isAfter(today)

    companion object {
        fun loading(date: LocalDate, today: LocalDate) =
            DayUiState(date, today, emptyList(), DayProgress(0, 0), is24h = true, haptics = true, nowMinute = null, loading = true)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DayViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
    initialDate: LocalDate,
    ticker: Flow<LocalDateTime> = minuteTicker(),
) : ViewModel() {

    private val clock = ticker.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    private val date = MutableStateFlow(initialDate)
    private val _messages = Channel<String>(Channel.BUFFERED)

    /** One-off messages for a snackbar. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    val state: StateFlow<DayUiState> = date
        .flatMapLatest { day ->
            combine(repo.observeDay(day), settings, clock) { d, s, now ->
                val today = now.toLocalDate()
                DayUiState(
                    date = day,
                    today = today,
                    items = d.items.sortedWith(compareBy({ it.block.startMinute }, { it.block.endMinute })),
                    progress = d.progress,
                    is24h = s.use24h,
                    haptics = s.haptics,
                    sound = s.sound,
                    nowMinute = if (day == today) now.hour * 60 + now.minute else null,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayUiState.loading(initialDate, LocalDate.now()))

    fun previousDay() { date.value = date.value.minusDays(1) }
    fun nextDay() { date.value = date.value.plusDays(1) }
    fun goTo(day: LocalDate) { date.value = day }

    /** Returns true when the block is being checked (not unchecked), so the UI can play the haptic. */
    fun toggle(blockId: Long): Boolean {
        val st = state.value
        val item = st.items.firstOrNull { it.block.id == blockId } ?: return false
        if (st.isFuture) {
            _messages.trySend("$FUTURE_DAY_REASON.")
            return false
        }
        val done = !item.completed
        viewModelScope.launch {
            try {
                repo.setCompleted(blockId, st.date, done)
            } catch (e: IllegalArgumentException) {
                _messages.trySend("${item.block.title} can't be changed on this day.")
            }
        }
        return done
    }

    fun move(blockId: Long, newStart: Int, newEnd: Int) {
        val title = titleOf(blockId)
        viewModelScope.launch {
            try {
                repo.moveBlock(blockId, newStart, newEnd)
            } catch (e: IllegalArgumentException) {
                _messages.trySend("Couldn't move $title. It may have been deleted.")
            }
        }
    }

    fun duplicate(blockId: Long) {
        val title = titleOf(blockId)
        viewModelScope.launch {
            try {
                repo.duplicateBlock(blockId)
                _messages.trySend("Duplicated $title.")
            } catch (e: IllegalArgumentException) {
                _messages.trySend("Couldn't duplicate $title. It may have been deleted.")
            }
        }
    }

    fun delete(blockId: Long) {
        val title = titleOf(blockId)
        viewModelScope.launch {
            try {
                repo.deleteBlock(blockId)
                _messages.trySend("Deleted $title.")
            } catch (e: IllegalArgumentException) {
                _messages.trySend("Couldn't delete $title.")
            }
        }
    }

    private fun titleOf(id: Long) = state.value.items.firstOrNull { it.block.id == id }?.block?.title ?: "this block"
}
