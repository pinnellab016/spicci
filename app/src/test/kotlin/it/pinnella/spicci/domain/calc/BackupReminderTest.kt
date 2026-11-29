package it.pinnella.spicci.domain.calc

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderTest {
    private val today = LocalDate.of(2026, 11, 29)
    private fun daysAgo(n: Long) = today.minusDays(n)

    @Test
    fun noExpensesNoWarning() {
        assertFalse(isBackupOverdue(firstExpenseEntered = null, lastExport = null, today = today))
        assertFalse(isBackupOverdue(firstExpenseEntered = null, lastExport = daysAgo(400), today = today))
    }

    @Test
    fun firstExpenseEnteredThirtyDaysAgoIsNotEnough() {
        assertFalse(isBackupOverdue(firstExpenseEntered = daysAgo(30), lastExport = null, today = today))
    }

    @Test
    fun firstExpenseEnteredThirtyOneDaysAgoAndNeverExported() {
        assertTrue(isBackupOverdue(firstExpenseEntered = daysAgo(31), lastExport = null, today = today))
    }

    @Test
    fun lastExportThirtyDaysAgoIsStillFine() {
        assertFalse(isBackupOverdue(firstExpenseEntered = daysAgo(200), lastExport = daysAgo(30), today = today))
    }

    @Test
    fun lastExportThirtyOneDaysAgoWarns() {
        assertTrue(isBackupOverdue(firstExpenseEntered = daysAgo(200), lastExport = daysAgo(31), today = today))
    }

    @Test
    fun exportToday() {
        assertFalse(isBackupOverdue(firstExpenseEntered = daysAgo(200), lastExport = today, today = today))
    }

    /** A clock moved back: the export looks like it is in the future. It counts as today, no warning. */
    @Test
    fun exportInTheFutureCountsAsToday() {
        assertFalse(isBackupOverdue(firstExpenseEntered = daysAgo(200), lastExport = today.plusDays(10), today = today))
        assertEquals(0L, daysSince(today.plusDays(10), today))
    }

    /** A first expense "entered in the future" (clock moved) is not older than 30 days. */
    @Test
    fun firstExpenseInTheFutureNoWarning() {
        assertFalse(isBackupOverdue(firstExpenseEntered = today.plusDays(3), lastExport = null, today = today))
    }

    /** Calendar days across months and a leap day: 31 October -> 1 December 2026 is 31 days. */
    @Test
    fun daysAreCalendarDays() {
        assertEquals(31L, daysSince(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 12, 1)))
        assertEquals(29L, daysSince(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 3, 1)))
        assertEquals(1L, daysSince(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun statusNeverExported() {
        val status = backupStatus(
            firstExpenseCreatedAt = null,
            lastExportAt = null,
            now = Instant.parse("2026-11-29T10:00:00Z"),
            zone = ZoneId.of("Europe/Rome"),
        )
        assertNull(status.lastExport)
        assertNull(status.daysSinceExport)
        assertFalse(status.overdue)
    }

    @Test
    fun statusTwelveDaysAgo() {
        val status = backupStatus(
            firstExpenseCreatedAt = Instant.parse("2026-01-10T08:00:00Z").toEpochMilli(),
            lastExportAt = Instant.parse("2026-11-03T18:30:00Z").toEpochMilli(),
            now = Instant.parse("2026-11-15T10:00:00Z"),
            zone = ZoneId.of("Europe/Rome"),
        )
        assertEquals(LocalDate.of(2026, 11, 3), status.lastExport)
        assertEquals(12L, status.daysSinceExport)
        assertFalse(status.overdue)
    }

    /**
     * Days are counted in the clock's zone. The export happened at 23:30 UTC on 28 October: already
     * 29 October in Rome, still 28 October in New York. "Now" is 23:30 UTC on 28 November: 29 November
     * in Rome, 28 November in New York. Both see 31 days; an hour earlier Rome is still on the 28th.
     */
    @Test
    fun statusFollowsTheZoneOfTheClock() {
        val export = Instant.parse("2026-10-28T23:30:00Z").toEpochMilli()
        val first = Instant.parse("2026-01-10T08:00:00Z").toEpochMilli()
        val now = Instant.parse("2026-11-28T23:30:00Z")

        val rome = backupStatus(first, export, now, ZoneId.of("Europe/Rome"))
        assertEquals(LocalDate.of(2026, 10, 29), rome.lastExport)
        assertEquals(31L, rome.daysSinceExport)
        assertTrue(rome.overdue)

        val newYork = backupStatus(first, export, now, ZoneId.of("America/New_York"))
        assertEquals(LocalDate.of(2026, 10, 28), newYork.lastExport)
        assertEquals(31L, newYork.daysSinceExport)
        assertTrue(newYork.overdue)

        // 22:30 UTC is 23:30 on 28 November in Rome: 30 days after 29 October, no warning yet.
        val earlier = Instant.parse("2026-11-28T22:30:00Z")
        val romeEarlier = backupStatus(first, export, earlier, ZoneId.of("Europe/Rome"))
        assertEquals(30L, romeEarlier.daysSinceExport)
        assertFalse(romeEarlier.overdue)
    }

    /** The first expense entered at 23:30 UTC: the zone decides whether it is 30 or 31 days old. */
    @Test
    fun firstExpenseDayFollowsTheZone() {
        val first = Instant.parse("2026-10-28T23:30:00Z").toEpochMilli()
        val now = Instant.parse("2026-11-28T12:00:00Z")
        // Rome: entered on 29 October, 30 days ago -> no warning.
        assertFalse(backupStatus(first, null, now, ZoneId.of("Europe/Rome")).overdue)
        // New York: entered on 28 October, 31 days ago -> warning.
        assertTrue(backupStatus(first, null, now, ZoneId.of("America/New_York")).overdue)
    }
}
