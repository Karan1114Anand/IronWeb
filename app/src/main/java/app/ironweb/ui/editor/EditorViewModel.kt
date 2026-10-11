package app.ironweb.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.data.BlockItem
import app.ironweb.data.LinkDraft
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** One link row in the editor; [key] is local and stable while editing, [id] 0 = new link. */
data class LinkRow(val key: Int, val id: Long = 0, val url: String = "", val title: String = "", val progressNote: String = "")

/** Everything the user can edit. Compared with the loaded original to detect unsaved changes. */
data class EditorForm(
    val title: String,
    val start: Int,
    val end: Int,
    val category: Category = Category.STUDY,
    val notes: String = "",
    val repeat: RecurrenceType = RecurrenceType.NONE,
    val repeatEnd: LocalDate? = null,
    /** null = use the default lead from settings. */
    val lead: Int? = null,
    val links: List<LinkRow> = emptyList(),
) {
    fun timeErrors(): List<String> = EditorValidation.validate(title, start, end) - EditorValidation.TITLE_BLANK
    fun errors(repeatStart: LocalDate): List<String> =
        EditorValidation.validate(title, start, end) +
            listOfNotNull(EditorValidation.validateRepeatEnd(repeatStart, repeatEnd.takeIf { repeat != RecurrenceType.NONE }))

    fun withLink(): EditorForm = copy(links = links + LinkRow(key = (links.maxOfOrNull { it.key } ?: 0) + 1))

    companion object {
        /** A new block: a one-hour slot at [start] (shortened at the end of the day). */
        fun new(start: Int): EditorForm {
            val s = start.coerceIn(0, 1425)
            return EditorForm(title = "", start = s, end = minOf(s + 60, 1440))
        }

        fun from(item: BlockItem): EditorForm {
            val b = item.block
            return EditorForm(
                title = b.title,
                start = b.startMinute,
                end = b.endMinute,
                category = b.category,
                notes = b.notes,
                repeat = b.recurrence.type,
                repeatEnd = b.recurrence.endDate,
                lead = b.reminderLeadMinutes,
                links = item.links.mapIndexed { i, l -> LinkRow(i + 1, l.id, l.url, l.title, l.progressNote) },
            )
        }
    }
}

data class EditorUiState(
    val isNew: Boolean,
    val form: EditorForm,
    val original: EditorForm,
    /** Recurrence start date: the selected date for a new block, kept as is for an existing block. */
    val repeatStart: LocalDate,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val is24h: Boolean = true,
    val defaultLead: Int = 10,
    val others: List<Block> = emptyList(),
    val saving: Boolean = false,
    val error: String? = null,
    val closed: Boolean = false,
) {
    val dirty: Boolean get() = !loading && !missing && form != original
    val canSave: Boolean get() = !loading && !saving && form.errors(repeatStart).isEmpty()
}

class EditorViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
    private val blockId: Long,
    private val date: LocalDate,
    startMinute: Int? = null,
    now: () -> LocalTime = LocalTime::now,
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val initialForm = EditorForm.new(startMinute ?: defaultStart(date, today(), now()))

    private val _state = MutableStateFlow(
        EditorUiState(isNew = blockId == 0L, form = initialForm, original = initialForm, repeatStart = date),
    )
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(settings, repo.observeDay(date)) { s, day -> s to day }.collect { (s, day) ->
                _state.update { st ->
                    val others = day.items.map { it.block }.filter { it.id != blockId }
                    val base = st.copy(is24h = s.use24h, defaultLead = s.defaultLeadMinutes, others = others)
                    if (!st.loading) return@update base
                    if (blockId == 0L) return@update base.copy(loading = false)
                    val item = day.items.firstOrNull { it.block.id == blockId }
                        ?: return@update base.copy(loading = false, missing = true)
                    val form = EditorForm.from(item)
                    base.copy(loading = false, form = form, original = form, repeatStart = item.block.recurrence.startDate)
                }
            }
        }
    }

    fun update(form: EditorForm) = _state.update { it.copy(form = form, error = null) }

    fun save() {
        val st = _state.value
        if (!st.canSave || st.closed) return
        val f = st.form
        val block = Block(
            id = blockId,
            title = f.title.trim(),
            startMinute = f.start,
            endMinute = f.end,
            category = f.category,
            recurrence = Recurrence(f.repeat, st.repeatStart, f.repeatEnd.takeIf { f.repeat != RecurrenceType.NONE }),
            notes = f.notes.trim(),
            reminderLeadMinutes = f.lead,
        )
        val links = f.links.filter { it.url.isNotBlank() }
            .map { LinkDraft(id = it.id, url = it.url.trim(), title = it.title.trim(), progressNote = it.progressNote) }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                repo.saveBlock(block, links)
                _state.update { it.copy(saving = false, closed = true) }
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(saving = false, error = "Couldn't save this block. It may have been deleted.") }
            }
        }
    }

    fun delete() {
        if (blockId == 0L) return
        viewModelScope.launch {
            try {
                repo.deleteBlock(blockId)
                _state.update { it.copy(closed = true) }
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(error = "Couldn't delete this block. It may already be gone.") }
            }
        }
    }

    companion object {
        /** Today: the next full hour (at most 23:00); other days: 09:00. */
        fun defaultStart(date: LocalDate, today: LocalDate, now: LocalTime): Int =
            if (date == today) ((now.hour + 1) * 60).coerceAtMost(23 * 60) else 9 * 60
    }
}
