package it.pinnella.spicci.ui

import android.net.Uri
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.FileDocuments
import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.backup.BackupDocuments
import it.pinnella.spicci.data.backup.DateNotSaved
import it.pinnella.spicci.data.backup.encodeBackup
import it.pinnella.spicci.data.backup.sampleBackup
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.backup.BackupMessage
import it.pinnella.spicci.ui.backup.BackupUiState
import it.pinnella.spicci.ui.backup.BackupViewModel
import it.pinnella.spicci.ui.backup.PendingImport
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Backup ViewModel on a real in-memory Room database, a fresh DataStore and plain files. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
    private lateinit var container: AppContainer
    private lateinit var viewModel: BackupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        container = testContainer(clock)
        viewModel = BackupViewModel(
            service = container.backupService,
            expenses = container.expenseRepository,
            lastExport = container.lastExportStore,
            recentlyDeleted = container.recentlyDeleted,
            documents = container.documents,
            clock = clock,
        )
    }

    @After
    fun tearDown() {
        stopViewModels(listOf(viewModel))
        container.database.close()
        Dispatchers.resetMain()
    }

    private fun await(condition: (BackupUiState) -> Boolean): BackupUiState =
        runBlocking { withTimeout(10_000) { viewModel.uiState.first { it.loaded && condition(it) } } }

    private fun tempFile(bytes: ByteArray? = null): File =
        File.createTempFile("spicci-backup-", ".json").apply {
            deleteOnExit()
            if (bytes != null) writeBytes(bytes) else delete()
        }

    private fun addExpense(cents: Long): Expense = runBlocking {
        val id = (container.categoryRepository.create("Casa", 7, "home") as CreateCategoryResult.Created).id
        val today = LocalDate.of(2026, 11, 15)
        val expenseId = container.expenseRepository.add(ExpenseDraft(cents, today, id), today, clock.millis())
        checkNotNull(container.expenseRepository.get(expenseId))
    }

    private fun expenseIds(): List<Long> = runBlocking { container.database.backupDao().expenses().map { it.id } }

    @Test
    fun neverExportedAtFirst() {
        val state = await { true }
        assertNull(state.status.lastExport)
        assertFalse(state.status.overdue)
        assertNull(state.message)
    }

    @Test
    fun exportWritesTheFileAndShowsTheDate() {
        addExpense(1_250)
        val target = tempFile()
        viewModel.export(Uri.fromFile(target))
        val state = await { it.message != null }
        assertEquals(BackupMessage.ExportDone, state.message)
        assertEquals(LocalDate.of(2026, 11, 15), state.status.lastExport)
        assertEquals(0L, state.status.daysSinceExport)
        assertTrue(target.readText().contains("\"amountCents\": 1250"))
    }

    @Test
    fun failedExportKeepsTheOldDate() {
        runBlocking { container.lastExportStore.set(Instant.parse("2026-11-03T18:30:00Z").toEpochMilli()) }
        // A folder cannot be opened as a file.
        val folder = File.createTempFile("spicci-", "").apply { delete(); mkdir(); deleteOnExit() }
        viewModel.export(Uri.fromFile(folder))
        val state = await { it.message != null }
        assertEquals(BackupMessage.ExportFailed, state.message)
        assertEquals(LocalDate.of(2026, 11, 3), state.status.lastExport)
        assertEquals(12L, state.status.daysSinceExport)
    }

    /** The picker has already created the file: a write failing half way must not leave it behind. */
    @Test
    fun failedWriteRemovesThePartialFile() {
        addExpense(1_250)
        val target = tempFile().apply { createNewFile() }
        val halfWay = BackupDocuments(
            openForWriting = { uri ->
                object : FileOutputStream(requireNotNull(uri.path)) {
                    override fun write(b: ByteArray) = write(b, 0, b.size)

                    override fun write(b: ByteArray, off: Int, len: Int) {
                        super.write(b, off, minOf(len, 50))
                        throw IOException("disk full")
                    }
                }
            },
            openForReading = FileDocuments.openForReading,
            delete = FileDocuments.delete,
        )
        val vm = BackupViewModel(
            container.backupService, container.expenseRepository, container.lastExportStore,
            container.recentlyDeleted, halfWay, clock,
        )
        try {
            vm.export(Uri.fromFile(target))
            val state = runBlocking { withTimeout(10_000) { vm.uiState.first { it.message != null } } }
            assertEquals(BackupMessage.ExportFailed, state.message)
            assertNull(state.status.lastExport)
            assertFalse(target.exists())
        } finally {
            stopViewModels(listOf(vm))
        }
    }

    @Test
    fun importAsksForConfirmationWithDateAndCountBeforeChangingAnything() {
        val kept = addExpense(4_200).id
        val sample = sampleBackup().copy(exportedAt = Instant.parse("2026-11-03T22:30:00Z"))
        viewModel.checkImport(Uri.fromFile(tempFile(encodeBackup(sample))))
        val state = await { it.pendingImport != null }
        // 22:30 UTC on 3 November is 23:30 in Rome: still the 3rd.
        assertEquals(PendingImport(backupDate = LocalDate.of(2026, 11, 3), expenseCount = 6), state.pendingImport)
        assertEquals(listOf(kept), expenseIds())

        viewModel.cancelImport()
        assertNull(await { it.pendingImport == null }.pendingImport)
        assertEquals(listOf(kept), expenseIds())
    }

    @Test
    fun confirmedImportReplacesTheDataAndTakesTheFilesDate() {
        addExpense(4_200)
        val sample = sampleBackup().copy(exportedAt = Instant.parse("2026-11-03T18:30:00Z"))
        viewModel.checkImport(Uri.fromFile(tempFile(encodeBackup(sample))))
        await { it.pendingImport != null }
        viewModel.confirmImport()
        val state = await { it.message != null }
        assertEquals(BackupMessage.ImportDone(6), state.message)
        assertEquals(sample.expenses.map { it.id }, expenseIds())
        assertEquals(LocalDate.of(2026, 11, 3), state.status.lastExport)
        assertEquals(12L, state.status.daysSinceExport)
    }

    /** An "Annulla" left from before the import would put an old expense among the new data. */
    @Test
    fun importEmptiesTheUndoOfTheLastDeletion() {
        val doomed = addExpense(4_200)
        runBlocking { container.expenseRepository.delete(doomed.id) }
        container.recentlyDeleted.remember(doomed, deletedAtMillis = clock.millis())
        assertNotNull(container.recentlyDeleted.entry.value)

        viewModel.checkImport(Uri.fromFile(tempFile(encodeBackup(sampleBackup()))))
        await { it.pendingImport != null }
        viewModel.confirmImport()
        assertEquals(BackupMessage.ImportDone(6), await { it.message != null }.message)
        assertNull(container.recentlyDeleted.entry.value)
    }

    @Test
    fun cancelledImportKeepsTheUndo() {
        val doomed = addExpense(4_200)
        runBlocking { container.expenseRepository.delete(doomed.id) }
        container.recentlyDeleted.remember(doomed, deletedAtMillis = clock.millis())
        viewModel.checkImport(Uri.fromFile(tempFile(encodeBackup(sampleBackup()))))
        await { it.pendingImport != null }
        viewModel.cancelImport()
        await { it.pendingImport == null }
        assertNotNull(container.recentlyDeleted.entry.value)
    }

    @Test
    fun invalidFileShowsAMessageAndChangesNothing() {
        val kept = addExpense(4_200).id
        runBlocking { container.lastExportStore.set(1_000L) }
        viewModel.checkImport(Uri.fromFile(tempFile("non è un backup".toByteArray())))
        val state = await { it.message != null }
        assertEquals(BackupMessage.InvalidFile, state.message)
        assertNull(state.pendingImport)
        assertEquals(listOf(kept), expenseIds())
        assertEquals(1_000L, runBlocking { container.lastExportStore.lastExportMillis.first() })
    }

    @Test
    fun newerVersionHasItsOwnMessage() {
        val text = encodeBackup(sampleBackup()).decodeToString().replace("\"schemaVersion\": 2", "\"schemaVersion\": 3")
        viewModel.checkImport(Uri.fromFile(tempFile(text.toByteArray())))
        assertEquals(BackupMessage.NewerVersion, await { it.message != null }.message)
    }

    @Test
    fun missingFileIsUnreadable() {
        viewModel.checkImport(Uri.fromFile(File("/non/esiste/spicci.json")))
        assertEquals(BackupMessage.Unreadable, await { it.message != null }.message)
    }

    @Test
    fun overdueAfterThirtyDaysWithoutBackup() {
        runBlocking {
            val id = (container.categoryRepository.create("Casa", 7, "home") as CreateCategoryResult.Created).id
            val entered = Instant.parse("2026-10-10T08:00:00Z").toEpochMilli()
            container.expenseRepository.add(ExpenseDraft(100, LocalDate.of(2026, 10, 10), id), LocalDate.of(2026, 10, 10), entered)
        }
        assertTrue(await { it.status.overdue }.status.overdue)
        runBlocking { container.lastExportStore.set(Instant.parse("2026-10-20T08:00:00Z").toEpochMilli()) }
        val fine = await { !it.status.overdue }
        assertEquals(26L, fine.status.daysSinceExport)
    }

    @Test
    fun exportWhoseDateCannotBeSavedKeepsTheFile() {
        // Same data, but a preferences store that cannot be written: the file is fine and must stay.
        val preferences = it.pinnella.spicci.data.testPreferences()
        val broken = AppContainer(
            database = container.database,
            clock = clock,
            preferences = DateNotSaved(preferences),
            documents = FileDocuments,
            appVersion = "0.6.0-test",
            methodNames = TestMethodNames,
        )
        val other = BackupViewModel(
            service = broken.backupService,
            expenses = broken.expenseRepository,
            lastExport = broken.lastExportStore,
            recentlyDeleted = broken.recentlyDeleted,
            documents = broken.documents,
            clock = clock,
        )
        try {
            addExpense(1_250)
            val target = tempFile()
            other.export(Uri.fromFile(target))
            val state = runBlocking { withTimeout(10_000) { other.uiState.first { it.loaded && it.message != null } } }
            assertEquals(BackupMessage.ExportDone, state.message)
            assertTrue(target.exists())
            assertTrue(target.readText().contains("\"amountCents\": 1250"))
        } finally {
            stopViewModels(listOf(other))
        }
    }
}
