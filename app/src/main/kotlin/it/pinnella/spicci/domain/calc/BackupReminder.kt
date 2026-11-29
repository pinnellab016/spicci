package it.pinnella.spicci.domain.calc

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** F17: after this many days without a backup the app warns (from the 31st day on). */
const val BACKUP_REMINDER_DAYS: Long = 30

/** What Settings and Backup show about the last export. */
data class BackupStatus(
    /** Calendar day of the last export in the clock's zone; null when the user never exported. */
    val lastExport: LocalDate?,
    /** Whole days from [lastExport] to today, never negative; null when never exported. */
    val daysSinceExport: Long?,
    /** The 30-day warning is due (see [isBackupOverdue]). */
    val overdue: Boolean,
)

/**
 * Whole calendar days from [from] to [today]. Zero when [from] is today or later: a clock moved
 * back (or an import from a phone ahead in time) never gives "−3 days ago".
 */
fun daysSince(from: LocalDate, today: LocalDate): Long = ChronoUnit.DAYS.between(from, today).coerceAtLeast(0)

/**
 * F17 (docs/SPEC.md, "Avviso dei 30 giorni"): true when there are expenses, the first one was
 * ENTERED more than 30 days ago and the last export is missing or more than 30 days old.
 * Both days are calendar days in the clock's zone; [firstExpenseEntered] is null without expenses.
 */
fun isBackupOverdue(firstExpenseEntered: LocalDate?, lastExport: LocalDate?, today: LocalDate): Boolean {
    if (firstExpenseEntered == null) return false
    if (daysSince(firstExpenseEntered, today) <= BACKUP_REMINDER_DAYS) return false
    return lastExport == null || daysSince(lastExport, today) > BACKUP_REMINDER_DAYS
}

/** The calendar day of an instant in milliseconds UTC, seen in [zone]. */
fun dayOf(epochMillis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

/**
 * [BackupStatus] from the stored moments: [firstExpenseCreatedAt] is the smallest creation moment
 * of the expenses (null without expenses), [lastExportAt] the moment of the last export or of the
 * imported file (null if never). [now] and [zone] come from the injected clock.
 */
fun backupStatus(firstExpenseCreatedAt: Long?, lastExportAt: Long?, now: Instant, zone: ZoneId): BackupStatus {
    val today = now.atZone(zone).toLocalDate()
    val lastExport = lastExportAt?.let { dayOf(it, zone) }
    return BackupStatus(
        lastExport = lastExport,
        daysSinceExport = lastExport?.let { daysSince(it, today) },
        overdue = isBackupOverdue(firstExpenseCreatedAt?.let { dayOf(it, zone) }, lastExport, today),
    )
}
