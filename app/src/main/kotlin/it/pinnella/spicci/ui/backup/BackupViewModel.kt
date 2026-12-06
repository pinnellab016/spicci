package it.pinnella.spicci.ui.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.backup.BackupDocuments
import it.pinnella.spicci.data.backup.BackupFile
import it.pinnella.spicci.data.backup.BackupService
import it.pinnella.spicci.data.backup.ExportResult
import it.pinnella.spicci.data.backup.ImportCheck
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.calc.BackupStatus
import it.pinnella.spicci.domain.calc.backupStatus
import it.pinnella.spicci.domain.calc.dayOf
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Outcome shown on the Backup page after an action. */
sealed interface BackupMessage {
    data object ExportDone : BackupMessage
    data object ExportFailed : BackupMessage
    data object NotExportable : BackupMessage
    data class ImportDone(val expenses: Int) : BackupMessage
    data object ImportFailed : BackupMessage
    data object InvalidFile : BackupMessage
    data object NewerVersion : BackupMessage
    data object TooLarge : BackupMessage
    data object Unreadable : BackupMessage
    data object NoFilePicker : BackupMessage
}

/** The confirmation asked before an import replaces the data (F16). */
data class PendingImport(
    /** Day of the backup's `exportedAt`, in the clock's zone. */
    val backupDate: LocalDate,
    val expenseCount: Int,
)

data class BackupUiState(
    val loaded: Boolean = false,
    val status: BackupStatus = BackupStatus(lastExport = null, daysSinceExport = null, overdue = false),
    /** An export or an import is running: the buttons wait. */
    val busy: Boolean = false,
    val pendingImport: PendingImport? = null,
    val message: BackupMessage? = null,
)

/**
 * Backup (F15, F16, F17). Export: the file the user created in the system picker gets the whole
 * data. Import: the chosen file is read and checked first; only a valid file is offered for
 * confirmation, and only after "Sostituisci" does it replace the data.
 */
class BackupViewModel(
    private val service: BackupService,
    expenses: ExpenseRepository,
    lastExport: LastExportStore,
    private val recentlyDeleted: RecentlyDeleted,
    private val documents: BackupDocuments,
    private val clock: Clock,
) : ViewModel() {

    private data class Local(
        val busy: Boolean = false,
        /** Validated, waiting for the user's confirmation. */
        val pending: BackupFile? = null,
        val message: BackupMessage? = null,
    )

    private val now = MutableStateFlow(clock.instant())
    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<BackupUiState> = combine(
        now,
        expenses.observeFirstCreatedAt(),
        lastExport.lastExportMillis,
        local,
    ) { instant, firstCreatedAt, lastExportAt, l ->
        BackupUiState(
            loaded = true,
            status = backupStatus(firstCreatedAt, lastExportAt, instant, clock.zone),
            busy = l.busy,
            pendingImport = l.pending?.let {
                PendingImport(backupDate = dayOf(it.exportedAt.toEpochMilli(), clock.zone), expenseCount = it.expenses.size)
            },
            message = l.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupUiState())

    /** Name proposed to the system picker: "spicci-backup-2026-11-29.json". */
    fun fileName(): String = service.fileName()

    /** The user created [uri] in the system picker: write the backup there. */
    fun export(uri: Uri) {
        if (!start()) return
        viewModelScope.launch {
            // Not cancelled by leaving the page: the date must follow what really happened to the file.
            val result = withContext(NonCancellable) {
                service.export { documents.openForWriting(uri) }.also { result ->
                    // The picker already created the file: do not leave an empty or partial one behind.
                    if (result !is ExportResult.Done) documents.delete(uri)
                }
            }
            finish(
                when (result) {
                    is ExportResult.Done -> BackupMessage.ExportDone
                    ExportResult.Failed -> BackupMessage.ExportFailed
                    is ExportResult.NotExportable -> BackupMessage.NotExportable
                },
            )
        }
    }

    /** The user picked [uri] to import: read and check it, then ask for confirmation. Nothing changes yet. */
    fun checkImport(uri: Uri) {
        if (!start()) return
        viewModelScope.launch {
            when (val check = service.check { documents.openForReading(uri) }) {
                is ImportCheck.Ready -> local.update { it.copy(busy = false, pending = check.file) }
                ImportCheck.TooLarge -> finish(BackupMessage.TooLarge)
                ImportCheck.NewerVersion -> finish(BackupMessage.NewerVersion)
                is ImportCheck.Invalid -> finish(BackupMessage.InvalidFile)
                ImportCheck.Unreadable -> finish(BackupMessage.Unreadable)
            }
        }
    }

    /** "Sostituisci": the checked file replaces every table. */
    fun confirmImport() {
        val file = local.value.pending ?: return
        if (local.value.busy) return
        local.update { it.copy(busy = true, pending = null, message = null) }
        // Before the transaction: no "Annulla" may put an old expense back while the data is replaced.
        // If the import fails, losing the undo of the last deletion is the lesser harm.
        recentlyDeleted.clear()
        viewModelScope.launch {
            val done = withContext(NonCancellable) { service.import(file) }
            finish(if (done) BackupMessage.ImportDone(file.expenses.size) else BackupMessage.ImportFailed)
        }
    }

    /** "Annulla" in the confirmation: nothing changes. */
    fun cancelImport() {
        local.update { it.copy(pending = null) }
    }

    /** The phone has no system file picker (it should never happen). */
    fun onFilePickerMissing() {
        local.update { it.copy(message = BackupMessage.NoFilePicker) }
    }

    /** Back to the foreground: "N giorni fa" may have changed. */
    fun refreshToday() {
        now.value = clock.instant()
    }

    private fun start(): Boolean {
        if (local.value.busy) return false
        local.update { it.copy(busy = true, pending = null, message = null) }
        return true
    }

    private fun finish(message: BackupMessage) {
        now.value = clock.instant()
        local.update { it.copy(busy = false, message = message) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BackupViewModel(
                    service = container.backupService,
                    expenses = container.expenseRepository,
                    lastExport = container.lastExportStore,
                    recentlyDeleted = container.recentlyDeleted,
                    documents = container.documents,
                    clock = container.clock,
                )
            }
        }
    }
}
