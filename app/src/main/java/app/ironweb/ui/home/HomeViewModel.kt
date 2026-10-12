package app.ironweb.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.BlockItem
import app.ironweb.data.QuestState
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.LevelInfo
import app.ironweb.domain.Levels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class HomeState(
    val date: LocalDate,
    val level: LevelInfo,
    val totalXp: Int,
    val streak: Int,
    val weekAverage: Double,
    val quests: List<QuestState>,
    val nextUp: NextUp?,
    val items: List<BlockItem>,
    val is24h: Boolean,
    val haptics: Boolean,
    val sound: Boolean = false,
    val loading: Boolean = false,
) {
    val next: BlockItem? get() = nextUp?.item
    val doneCount: Int get() = items.count { it.completed }

    companion object {
        fun loading(date: LocalDate) = HomeState(
            date, Levels.info(0), 0, 0, 0.0, emptyList(), null, emptyList(), is24h = true, haptics = true, loading = true,
        )
    }
}

/** Emits now, then at the start of every following minute. */
fun minuteTicker(now: () -> LocalDateTime = LocalDateTime::now): Flow<LocalDateTime> = flow {
    while (true) {
        val t = now()
        emit(t)
        delay(((60 - t.second) * 1000L - t.nano / 1_000_000).coerceAtLeast(1L))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
    ticker: Flow<LocalDateTime> = minuteTicker(),
) : ViewModel() {

    private val clock = ticker.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** The repository captures "today" at subscription, so every date change re-subscribes. */
    private val date: Flow<LocalDate> = clock.map { it.toLocalDate() }.distinctUntilChanged()

    val state: StateFlow<HomeState> = date
        .onEach { ensureQuests(it) }
        .flatMapLatest { day ->
            combine(repo.observeDay(day), repo.observeTotals(), settings, clock) { d, totals, s, now ->
                if (d.quests.isEmpty() && d.items.isNotEmpty()) ensureQuests(day)
                HomeState(
                    date = day,
                    level = totals.level,
                    totalXp = totals.totalXp,
                    streak = totals.streak,
                    weekAverage = totals.weekAverage,
                    quests = d.quests,
                    nextUp = NextBlock.select(d.items, now.hour * 60 + now.minute),
                    items = d.items.sortedWith(compareBy({ it.block.startMinute }, { it.block.endMinute })),
                    is24h = s.use24h,
                    haptics = s.haptics,
                    sound = s.sound,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState.loading(LocalDate.now()))

    /** Called when the screen opens; idempotent. */
    fun onOpened() = ensureQuests(LocalDate.now())

    fun setCompleted(item: BlockItem, done: Boolean) {
        val day = state.value.date
        viewModelScope.launch {
            runCatching { repo.setCompleted(item.block.id, day, done) }
        }
    }

    private fun ensureQuests(day: LocalDate) {
        viewModelScope.launch { runCatching { repo.ensureQuests(day) } }
    }
}
