package app.ironweb.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ironweb.ReminderRescheduler
import app.ironweb.data.Repository
import app.ironweb.data.Settings
import app.ironweb.domain.Category
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** What the backup dialogs should show. */
sealed interface BackupDialog {
    data object None : BackupDialog
    /** The file was read and is waiting for the user to confirm replacing everything. */
    data class ConfirmImport(val json: String) : BackupDialog
    data class Error(val title: String, val message: String) : BackupDialog
}

class SettingsViewModel(
    private val repo: Repository,
    settings: Flow<Settings>,
    private val update: suspend ((Settings) -> Settings) -> Unit,
    private val rescheduler: ReminderRescheduler,
    private val recomputeDelayMs: Long = 250,
) : ViewModel() {

    val settings: StateFlow<Settings> = settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    private val _dialog = MutableStateFlow<BackupDialog>(BackupDialog.None)
    val dialog: StateFlow<BackupDialog> = _dialog

    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-off snackbar messages. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    private var writeJob: Job? = null
    private var recomputeJob: Job? = null

    private fun change(reschedule: Boolean = false, transform: (Settings) -> Settings) {
        val previous = writeJob
        writeJob = viewModelScope.launch {
            previous?.join()
            update(transform)
            if (reschedule) rescheduler.rescheduleAll()
        }
    }

    fun setWeekStart(day: DayOfWeek) = change { it.copy(weekStart = day) }
    fun setUse24h(on: Boolean) = change { it.copy(use24h = on) }
    fun setSound(on: Boolean) = change { it.copy(sound = on) }
    fun setHaptics(on: Boolean) = change { it.copy(haptics = on) }
    fun setDefaultLead(minutes: Int) = change(reschedule = true) { it.copy(defaultLeadMinutes = minutes) }
    fun setSummaryMinute(minute: Int) = change(reschedule = true) { it.copy(summaryMinute = minute) }
    fun setStreakCheckMinute(minute: Int) = change(reschedule = true) { it.copy(streakCheckMinute = minute) }
    fun setWeeklyBonusMax(value: Int) = change { it.copy(weeklyBonusMax = value.coerceIn(0, SettingsMath.BONUS_MAX)) }

    /** Applies the value on slider release; today's XP is recomputed once after the last change settles. */
    fun setMultiplier(category: Category, value: Double) {
        val v = SettingsMath.multiplier(value)
        change { it.copy(multipliers = it.multipliers + (category to v)) }
        val writes = writeJob
        recomputeJob?.cancel()
        recomputeJob = viewModelScope.launch {
            delay(recomputeDelayMs)
            writes?.join()
            repo.recomputeToday()
        }
    }

    // ------------------------------------------------------------------ backup

    suspend fun export(write: suspend (String) -> Result<Unit>) {
        val json = try {
            repo.exportJson()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _dialog.value = BackupDialog.Error("Export failed", "Couldn't prepare the backup. Your data is unchanged.")
            return
        }
        write(json).fold(
            onSuccess = { _messages.trySend("Backup saved") },
            onFailure = { _dialog.value = BackupDialog.Error("Export failed", readable(it)) },
        )
    }

    /** Reads the chosen file; on success asks the user to confirm before anything is replaced. */
    suspend fun chooseImport(read: suspend () -> Result<String>) {
        read().fold(
            onSuccess = { _dialog.value = BackupDialog.ConfirmImport(it) },
            onFailure = { _dialog.value = BackupDialog.Error("Import failed", readable(it)) },
        )
    }

    fun confirmImport() {
        val pending = _dialog.value as? BackupDialog.ConfirmImport ?: return
        _dialog.value = BackupDialog.None
        viewModelScope.launch {
            repo.importJson(pending.json).fold(
                onSuccess = {
                    rescheduler.rescheduleAll()
                    _messages.trySend("Backup restored")
                },
                onFailure = { _dialog.value = BackupDialog.Error("Import failed", readable(it)) },
            )
        }
    }

    fun dismissDialog() { _dialog.value = BackupDialog.None }

    private fun readable(t: Throwable): String {
        val m = t.message?.trim().orEmpty()
        return when {
            m.isEmpty() -> "Something went wrong. Your data is unchanged."
            m.length > MAX_MESSAGE -> m.take(MAX_MESSAGE).trimEnd() + "…"
            else -> m
        }
    }

    private companion object { const val MAX_MESSAGE = 240 }
}
