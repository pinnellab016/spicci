package it.pinnella.spicci.data.backup

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.BudgetEntity
import it.pinnella.spicci.data.db.CategoryEntity
import it.pinnella.spicci.data.db.ExpenseEntity
import it.pinnella.spicci.data.db.PaymentMethodEntity
import it.pinnella.spicci.data.db.PaymentMethodNames
import it.pinnella.spicci.data.db.SubcategoryEntity
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.monthFromKey
import it.pinnella.spicci.data.repo.monthKey
import it.pinnella.spicci.domain.model.PaymentMethodType
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.SyncFailedException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Largest file accepted by the import: 10 MB. A backup with 5.000 expenses is about 1,5 MB; a
 * larger file is not a Spicci backup and is not even read to the end.
 */
const val MAX_BACKUP_BYTES: Int = 10 * 1024 * 1024

sealed interface ExportResult {
    data class Done(val file: BackupFile) : ExportResult

    /** Nothing was written, or the write did not finish: the date of the last export is unchanged. */
    data object Failed : ExportResult

    /**
     * The data would not read back or not pass the import checks, so nothing was written. It cannot
     * happen with data the app wrote; if it ever does, it is a bug to report, not a retry.
     * [reason] says which rows are to blame, for tests and logs.
     */
    data class NotExportable(val reason: String) : ExportResult
}

/** Outcome of reading a file chosen for import. Only [Ready] may go on to [BackupService.import]. */
sealed interface ImportCheck {
    /** Decoded and validated: ask the user to confirm, showing the date and the number of expenses. */
    data class Ready(val file: BackupFile) : ImportCheck

    data object TooLarge : ImportCheck

    data object NewerVersion : ImportCheck

    /** Not a valid backup; [reason] is for tests and logs. */
    data class Invalid(val reason: String) : ImportCheck

    /** The file could not be opened or read. */
    data object Unreadable : ImportCheck
}

/**
 * F15 and F16 (docs/PIANO-TECNICO.md, section 5). The export reads every table in one read
 * transaction; the import checks the whole file first and then replaces every table in one write
 * transaction, so an invalid file or a failure half way never changes the data.
 */
class BackupService(
    private val db: AppDatabase,
    private val lastExport: LastExportStore,
    private val clock: Clock,
    /** Informative, written into the file. */
    private val appVersion: String,
    /** For the methods added while reading a version 1 file (F25). */
    private val methodNames: PaymentMethodNames,
) {
    private val dao = db.backupDao()

    /** "spicci-backup-2026-11-29.json", with today's date from the clock. */
    fun fileName(): String = "spicci-backup-${LocalDate.now(clock)}.json"

    /** Every table as it is now, read in one transaction so the file is consistent. */
    suspend fun snapshot(): BackupFile {
        // Milliseconds only: the moment must come back identical from the file.
        val exportedAt = Instant.ofEpochMilli(clock.millis())
        return db.withReadTransaction {
            val categories = dao.categories().map { it.toBackup() }
            val subcategories = dao.subcategories().map { it.toBackup() }
            val paymentMethods = dao.paymentMethods().map { it.toBackup() }
            val budgets = dao.budgets().map { it.toBackup() }
            val expenses = dao.expenses().map { it.toBackup() }
            BackupFile(
                exportedAt = exportedAt,
                appVersion = appVersion,
                counts = BackupCounts(
                    categories = categories.size,
                    subcategories = subcategories.size,
                    paymentMethods = paymentMethods.size,
                    budgets = budgets.size,
                    expenses = expenses.size,
                ),
                expensesTotalCents = checkNotNull(expensesTotal(expenses)) { "Total of the expenses overflows" },
                categories = categories,
                subcategories = subcategories,
                paymentMethods = paymentMethods,
                budgets = budgets,
                expenses = expenses,
            )
        }
    }

    /**
     * F15: writes the backup into the stream [open] gives (truncated), and only after the whole
     * file is written updates the date of the last export. The file is built and checked in memory
     * first: it must read back identical and pass the import checks, or nothing is written.
     */
    suspend fun export(open: () -> OutputStream): ExportResult = withContext(Dispatchers.IO) {
        val file: BackupFile
        try {
            file = snapshot()
            val bytes = encodeBackup(file)
            notExportableReason(file, bytes, methodNames)?.let { return@withContext ExportResult.NotExportable(it) }
            open().use { stream ->
                stream.write(bytes)
                stream.flush()
                syncToDisk(stream)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext ExportResult.Failed
        }
        // The whole file is written: from here on the export counts as done, and the file must stay.
        // If only the date cannot be saved, it keeps its previous value (as after an import).
        try {
            lastExport.set(file.exportedAt.toEpochMilli())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not a failure of the export.
        }
        ExportResult.Done(file)
    }

    /** F16, steps 1–4: reads at most [MAX_BACKUP_BYTES], decodes, checks the version and validates. */
    suspend fun check(open: () -> InputStream): ImportCheck = withContext(Dispatchers.IO) {
        val bytes = try {
            open().use { readAtMost(it, MAX_BACKUP_BYTES) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext ImportCheck.Unreadable
        }
        if (bytes == null) return@withContext ImportCheck.TooLarge
        when (val decoded = decodeBackup(bytes, methodNames)) {
            DecodeResult.NewerVersion -> ImportCheck.NewerVersion
            is DecodeResult.Invalid -> ImportCheck.Invalid(decoded.reason)
            is DecodeResult.Decoded -> {
                val issues = validateBackup(decoded.file)
                if (issues.isEmpty()) ImportCheck.Ready(decoded.file) else ImportCheck.Invalid(issues.joinToString())
            }
        }
    }

    /**
     * F16, step 6, after the user confirmed: in one write transaction, deletes every table and
     * inserts the file's rows with their ids, parents before children. Any exception rolls the
     * whole transaction back. The default payment methods are not seeded again: only the file's
     * remain. Then the date of the last export becomes the file's `exportedAt`.
     * Returns false when nothing changed.
     */
    suspend fun import(file: BackupFile): Boolean = withContext(Dispatchers.IO) {
        // Never write a file that was not validated, whoever calls this.
        if (validateBackup(file).isNotEmpty()) return@withContext false
        try {
            db.withWriteTransaction<Unit> {
                dao.deleteExpenses()
                dao.deleteSubcategories()
                dao.deleteCategories()
                dao.deletePaymentMethods()
                dao.deleteBudgets()
                dao.insertCategories(file.categories.map { it.toEntity() })
                dao.insertSubcategories(file.subcategories.map { it.toEntity() })
                dao.insertPaymentMethods(file.paymentMethods.map { it.toEntity() })
                dao.insertBudgets(file.budgets.map { it.toEntity() })
                dao.insertExpenses(file.expenses.map { it.toEntity() })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext false
        }
        // The data is replaced: from here on the import counts as done. If only the date cannot be
        // saved, it keeps its previous value, which may move the 30-day warning earlier or later.
        try {
            lastExport.set(file.exportedAt.toEpochMilli())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // See above: not a failure of the import.
        }
        true
    }
}

/** Why [bytes], the encoding of [file], must not be written; null when it can be. */
private fun notExportableReason(file: BackupFile, bytes: ByteArray, methodNames: PaymentMethodNames): String? {
    val issues = validateBackup(file)
    if (issues.isNotEmpty()) return issues.joinToString()
    return when (val decoded = decodeBackup(bytes, methodNames)) {
        is DecodeResult.Decoded -> if (decoded.file == file) null else "does not read back identical"
        DecodeResult.NewerVersion -> "reads back as a newer version"
        is DecodeResult.Invalid -> "does not read back: ${decoded.reason}"
    }
}

/**
 * Puts the written bytes on the disk before the date says "exported" (content providers give a
 * file stream). Best effort: cloud providers often give a pipe, which cannot be synced; there the
 * provider owns the bytes once the stream is closed, so the export still counts as done.
 */
internal fun syncToDisk(stream: OutputStream) {
    val fileStream = stream as? FileOutputStream ?: return
    try {
        fileStream.fd.sync()
    } catch (e: SyncFailedException) {
        // A pipe or socket: nothing to sync.
    }
}

/** The whole stream, or null as soon as it goes over [limit] bytes. */
internal fun readAtMost(input: InputStream, limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) return out.toByteArray()
        if (out.size() + read > limit) return null
        out.write(buffer, 0, read)
    }
}

private fun CategoryEntity.toBackup() =
    BackupCategory(id = id, name = name, colorIndex = colorIndex, iconKey = iconKey, position = position, archived = archived)

private fun SubcategoryEntity.toBackup() =
    BackupSubcategory(id = id, categoryId = categoryId, name = name, position = position, archived = archived)

private fun PaymentMethodEntity.toBackup() = BackupPaymentMethod(
    id = id,
    name = name,
    type = checkNotNull(PaymentMethodType.fromKey(type)) { "Unknown payment method type: $type" },
    position = position,
    archived = archived,
)

private fun BudgetEntity.toBackup() = BackupBudget(validFrom = monthFromKey(validFromMonth), amountCents = amountCents)

private fun ExpenseEntity.toBackup() = BackupExpense(
    id = id,
    amountCents = amountCents,
    date = LocalDate.ofEpochDay(dateEpochDay),
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    paymentMethodId = paymentMethodId,
    note = note,
    createdAtMillis = createdAt,
)

private fun BackupCategory.toEntity() =
    CategoryEntity(id = id, name = name, colorIndex = colorIndex, iconKey = iconKey, position = position, archived = archived)

private fun BackupSubcategory.toEntity() =
    SubcategoryEntity(id = id, categoryId = categoryId, name = name, position = position, archived = archived)

private fun BackupPaymentMethod.toEntity() =
    PaymentMethodEntity(id = id, name = name, type = type.key, position = position, archived = archived)

private fun BackupBudget.toEntity() = BudgetEntity(validFromMonth = monthKey(validFrom), amountCents = amountCents)

private fun BackupExpense.toEntity() = ExpenseEntity(
    id = id,
    amountCents = amountCents,
    dateEpochDay = date.toEpochDay(),
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    paymentMethodId = paymentMethodId,
    note = note,
    createdAt = createdAtMillis,
)
