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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LinksState(val blockTitle: String, val links: List<LinkEntity>, val loading: Boolean = false)

class LinksViewModel(private val repo: Repository, private val blockId: Long) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val state: StateFlow<LinksState> = combine(
        flow { emit(repo.blockTitle(blockId).orEmpty()) },
        repo.observeLinks(blockId),
    ) { title, links -> LinksState(title, links) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LinksState("", emptyList(), loading = true))

    /** Note saves must survive the screen closing (they are flushed on dispose). */
    fun saveNote(linkId: Long, note: String) {
        viewModelScope.launch(NonCancellable) { safely { repo.saveProgressNote(linkId, note) } }
    }

    fun remove(linkId: Long) {
        viewModelScope.launch { safely { repo.deleteLink(linkId); _messages.trySend("Link removed") } }
    }

    fun message(text: String) { _messages.trySend(text) }

    private suspend fun safely(block: suspend () -> Unit) {
        try { block() } catch (e: CancellationException) { throw e } catch (e: IllegalArgumentException) {
            // The link was removed meanwhile; nothing to save.
        }
    }
}
