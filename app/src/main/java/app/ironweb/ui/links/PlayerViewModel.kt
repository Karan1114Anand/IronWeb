package app.ironweb.ui.links

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.Repository
import app.ironweb.data.db.LinkEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface PlayerLinkState {
    data object Loading : PlayerLinkState
    data object Missing : PlayerLinkState
    data class Loaded(val link: LinkEntity) : PlayerLinkState
}

class PlayerViewModel(private val repo: Repository, private val linkId: Long) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val state: StateFlow<PlayerLinkState> = repo.observeLink(linkId)
        .map { if (it == null) PlayerLinkState.Missing else PlayerLinkState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerLinkState.Loading)

    /**
     * Progress writes run NonCancellable so the final flush on back/dispose lands even while the
     * ViewModel is being cleared. Videos grant no XP; the repository only marks the link finished.
     */
    fun record(positionSec: Int, durationSec: Int) {
        viewModelScope.launch(NonCancellable) {
            safely { repo.recordVideoProgress(linkId, positionSec, durationSec, LocalDate.now()) }
        }
    }

    fun saveNote(note: String) {
        viewModelScope.launch(NonCancellable) { safely { repo.saveProgressNote(linkId, note) } }
    }

    fun remove(onDone: () -> Unit) {
        viewModelScope.launch { safely { repo.deleteLink(linkId) }; onDone() }
    }

    fun message(text: String) { _messages.trySend(text) }

    private suspend fun safely(block: suspend () -> Unit) {
        try { block() } catch (e: CancellationException) { throw e } catch (e: IllegalArgumentException) {
            // The link was removed meanwhile.
        }
    }
}
