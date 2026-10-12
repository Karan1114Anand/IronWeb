package app.ironweb.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.QuestState
import app.ironweb.data.Repository
import app.ironweb.domain.BadgeKey
import app.ironweb.domain.LevelInfo
import app.ironweb.domain.Levels
import app.ironweb.ui.home.minuteTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

data class ProgressState(
    val level: LevelInfo,
    val totalXp: Int,
    val streak: Int,
    val bestStreak: Int,
    val weekAverage: Double,
    val quests: List<QuestState>,
    /** Unlock date per earned badge; badges missing from the map are locked. */
    val badgeDates: Map<BadgeKey, LocalDate>,
    val loading: Boolean = false,
) {
    val earnedCount: Int get() = badgeDates.size

    companion object {
        val Loading = ProgressState(Levels.info(0), 0, 0, 0, 0.0, emptyList(), emptyMap(), loading = true)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(
    repo: Repository,
    ticker: Flow<LocalDateTime> = minuteTicker(),
) : ViewModel() {
    val state: StateFlow<ProgressState> = ticker
        .map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { day ->
            combine(repo.observeDay(day), repo.observeTotals()) { d, t ->
                ProgressState(t.level, t.totalXp, t.streak, t.bestStreak, t.weekAverage, d.quests, t.badgeDates)
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState.Loading)
}
