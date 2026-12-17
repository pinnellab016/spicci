package it.pinnella.spicci.data.backup

import it.pinnella.spicci.domain.model.PaymentMethodType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

// The backup file of docs/PIANO-TECNICO.md, section 5, as typed data. Ids are kept, so an
// export-import round trip gives identical tables. Amounts are always whole cents (Long).

/** `format` of every Spicci backup. */
const val BACKUP_FORMAT = "spicci-backup"

/**
 * Version of the file layout; independent of the Room database version. 2 since 1.2.0: payment methods have a
 * type (F25). Version 1 files are still read (BackupCodec).
 */
const val BACKUP_SCHEMA_VERSION = 2

data class BackupFile(
    /** Moment of the export, to the millisecond. After an import it becomes the "last export". */
    val exportedAt: Instant,
    /** Informative only: the app version that wrote the file. */
    val appVersion: String,
    val counts: BackupCounts,
    val expensesTotalCents: Long,
    val categories: List<BackupCategory>,
    val subcategories: List<BackupSubcategory>,
    val paymentMethods: List<BackupPaymentMethod>,
    val budgets: List<BackupBudget>,
    val expenses: List<BackupExpense>,
)

data class BackupCounts(
    val categories: Int,
    val subcategories: Int,
    val paymentMethods: Int,
    val budgets: Int,
    val expenses: Int,
)

data class BackupCategory(
    val id: Long,
    val name: String,
    val colorIndex: Int,
    val iconKey: String,
    val position: Int,
    val archived: Boolean,
)

data class BackupSubcategory(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val position: Int,
    val archived: Boolean,
)

data class BackupPaymentMethod(
    val id: Long,
    val name: String,
    val type: PaymentMethodType,
    val position: Int,
    val archived: Boolean,
)

data class BackupBudget(
    val validFrom: YearMonth,
    val amountCents: Long,
)

data class BackupExpense(
    val id: Long,
    val amountCents: Long,
    val date: LocalDate,
    val categoryId: Long,
    val subcategoryId: Long?,
    val paymentMethodId: Long?,
    val note: String?,
    /** Milliseconds UTC, as in the database: the file keeps the milliseconds. */
    val createdAtMillis: Long,
)
