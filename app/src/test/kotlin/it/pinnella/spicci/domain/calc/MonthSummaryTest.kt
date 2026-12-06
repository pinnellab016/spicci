package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.Expense
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthSummaryTest {
    private val november = YearMonth.of(2026, 11)

    // --- budgetFor (rule 4, criterion 6) ---

    @Test
    fun noBudgetAtAll() {
        assertNull(budgetFor(november, emptyList()))
    }

    @Test
    fun budgetSetInTheMonthItself() {
        assertEquals(140_000L, budgetFor(november, listOf(Budget(november, 140_000))))
    }

    @Test
    fun budgetStaysValidInTheFollowingMonths() {
        val budgets = listOf(Budget(YearMonth.of(2026, 3), 100_000))
        assertEquals(100_000L, budgetFor(november, budgets))
        assertEquals(100_000L, budgetFor(YearMonth.of(2027, 1), budgets))
    }

    @Test
    fun budgetNeverReachesBackToEarlierMonths() {
        val budgets = listOf(Budget(november, 140_000))
        assertNull(budgetFor(YearMonth.of(2026, 10), budgets))
    }

    @Test
    fun budgetChangedMidMonthLeavesPastMonthsAlone() {
        // 1.000 € from March, changed to 1.400 € in November (in any order in the list).
        val budgets = listOf(Budget(november, 140_000), Budget(YearMonth.of(2026, 3), 100_000))
        assertEquals(100_000L, budgetFor(YearMonth.of(2026, 10), budgets))
        assertEquals(100_000L, budgetFor(YearMonth.of(2026, 3), budgets))
        assertEquals(140_000L, budgetFor(november, budgets))
        assertEquals(140_000L, budgetFor(YearMonth.of(2026, 12), budgets))
        assertNull(budgetFor(YearMonth.of(2026, 2), budgets))
    }

    @Test
    fun latestValueWinsAcrossYears() {
        val budgets = listOf(
            Budget(YearMonth.of(2025, 12), 90_000),
            Budget(YearMonth.of(2026, 1), 95_000),
            Budget(YearMonth.of(2026, 6), 120_000),
        )
        assertEquals(90_000L, budgetFor(YearMonth.of(2025, 12), budgets))
        assertEquals(95_000L, budgetFor(YearMonth.of(2026, 5), budgets))
        assertEquals(120_000L, budgetFor(YearMonth.of(2026, 6), budgets))
    }

    // --- remainingDays: today INCLUDED ---

    @Test
    fun remainingDaysIncludeToday() {
        assertEquals(16, remainingDays(november, LocalDate.of(2026, 11, 15)))
        assertEquals(30, remainingDays(november, LocalDate.of(2026, 11, 1)))
        assertEquals(1, remainingDays(november, LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun remainingDaysInMonthsOf28To31Days() {
        // 28 (February 2026), 29 (February 2028, leap year), 30 (November), 31 (December).
        assertEquals(28, remainingDays(YearMonth.of(2026, 2), LocalDate.of(2026, 2, 1)))
        assertEquals(1, remainingDays(YearMonth.of(2026, 2), LocalDate.of(2026, 2, 28)))
        assertEquals(29, remainingDays(YearMonth.of(2028, 2), LocalDate.of(2028, 2, 1)))
        assertEquals(2, remainingDays(YearMonth.of(2028, 2), LocalDate.of(2028, 2, 28)))
        assertEquals(1, remainingDays(YearMonth.of(2028, 2), LocalDate.of(2028, 2, 29)))
        assertEquals(31, remainingDays(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 1)))
        assertEquals(1, remainingDays(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun pastMonthHasNoDaysLeftAndALaterMonthHasThemAll() {
        assertEquals(0, remainingDays(YearMonth.of(2026, 10), LocalDate.of(2026, 11, 1)))
        assertEquals(0, remainingDays(YearMonth.of(2025, 12), LocalDate.of(2026, 1, 1)))
        assertEquals(31, remainingDays(YearMonth.of(2026, 12), LocalDate.of(2026, 11, 30)))
    }

    // --- dailyAllowance: rounded DOWN to the cent ---

    @Test
    fun controlExampleOfThePlan() {
        // Day 15 of 30, residual 412,60 € -> 16 days -> 25,7875 € -> 25,78 €.
        assertEquals(2578L, dailyAllowance(41_260, november, LocalDate.of(2026, 11, 15)))
    }

    @Test
    fun allowanceIsRoundedDownNeverUp() {
        // 100,00 € over 3 days = 33,333... -> 33,33; 0,02 € over 3 days -> 0,00.
        assertEquals(3333L, dailyAllowance(10_000, november, LocalDate.of(2026, 11, 28)))
        assertEquals(0L, dailyAllowance(2, november, LocalDate.of(2026, 11, 28)))
        // 0,99 € left over 2 days = 0,495 -> 0,49 (not 0,50).
        assertEquals(49L, dailyAllowance(99, november, LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun lastDayAllowanceIsTheResidual() {
        assertEquals(41_261L, dailyAllowance(41_261, november, LocalDate.of(2026, 11, 30)))
        assertEquals(1L, dailyAllowance(1, YearMonth.of(2028, 2), LocalDate.of(2028, 2, 29)))
    }

    @Test
    fun firstDayAllowanceSplitsOverTheWholeMonth() {
        assertEquals(4666L, dailyAllowance(140_000, november, LocalDate.of(2026, 11, 1)))
        assertEquals(4516L, dailyAllowance(140_000, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 1)))
        assertEquals(5000L, dailyAllowance(140_000, YearMonth.of(2026, 2), LocalDate.of(2026, 2, 1)))
        assertEquals(4827L, dailyAllowance(140_000, YearMonth.of(2028, 2), LocalDate.of(2028, 2, 1)))
    }

    @Test
    fun zeroResidualGivesZeroAllowance() {
        assertEquals(0L, dailyAllowance(0, november, LocalDate.of(2026, 11, 15)))
    }

    @Test
    fun noAllowanceWhenOverBudgetOrInAPastMonth() {
        assertNull(dailyAllowance(-1, november, LocalDate.of(2026, 11, 15)))
        assertNull(dailyAllowance(41_260, YearMonth.of(2026, 10), LocalDate.of(2026, 11, 15)))
    }

    // --- monthSummary ---

    @Test
    fun controlExampleSummary() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 15), spentCents = 98_740, budgetCents = 140_000)
        assertEquals(41_260L, summary.residualCents)
        assertEquals(16, summary.remainingDays)
        assertEquals(2578L, summary.dailyAllowanceCents)
        assertFalse(summary.overBudget)
        assertFalse(summary.isPast)
        // 987,40 / 1.400,00 = 70,53% -> 71%, as in home.html.
        assertEquals(71, summary.spentPercent)
        assertEquals(705, summary.spentPermille)
    }

    @Test
    fun spentEqualToBudgetIsNotOverAndLeavesZeroPerDay() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 15), spentCents = 140_000, budgetCents = 140_000)
        assertFalse(summary.overBudget)
        assertEquals(0L, summary.residualCents)
        assertEquals(0L, summary.dailyAllowanceCents)
        assertEquals(100, summary.spentPercent)
        assertEquals(1000, summary.spentPermille)
    }

    @Test
    fun oneCentOverIsOverBudget() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 15), spentCents = 140_001, budgetCents = 140_000)
        assertTrue(summary.overBudget)
        assertEquals(-1L, summary.residualCents)
        assertNull(summary.dailyAllowanceCents)
        assertEquals(16, summary.remainingDays)
        assertEquals(1000, summary.spentPermille)
    }

    @Test
    fun negativeResidualAsInTheOverBudgetMockup() {
        // home-budget-superato.html: spent 1.462,40 € on 1.400,00 € -> residual −62,40 €.
        val summary = monthSummary(YearMonth.of(2026, 10), LocalDate.of(2026, 11, 15), 146_240, 140_000)
        assertTrue(summary.overBudget)
        assertEquals(-6_240L, summary.residualCents)
        // The bar is full; the percentage is the real one, not capped.
        assertEquals(1000, summary.spentPermille)
        assertEquals(104, summary.spentPercent)
    }

    @Test
    fun noBudgetShowsOnlyWhatWasSpent() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 15), spentCents = 2_350, budgetCents = null)
        assertEquals(2_350L, summary.spentCents)
        assertNull(summary.budgetCents)
        assertNull(summary.residualCents)
        assertNull(summary.dailyAllowanceCents)
        assertNull(summary.spentPercent)
        assertNull(summary.spentPermille)
        assertFalse(summary.overBudget)
    }

    @Test
    fun pastMonthHasNoDaysNorAllowance() {
        val summary = monthSummary(YearMonth.of(2026, 10), LocalDate.of(2026, 11, 1), 50_000, 140_000)
        assertTrue(summary.isPast)
        assertNull(summary.remainingDays)
        assertNull(summary.dailyAllowanceCents)
        assertEquals(90_000L, summary.residualCents)
    }

    @Test
    fun nothingSpentYet() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 1), 0, 140_000)
        assertEquals(140_000L, summary.residualCents)
        assertEquals(0, summary.spentPercent)
        assertEquals(0, summary.spentPermille)
        assertEquals(4666L, summary.dailyAllowanceCents)
    }

    @Test
    fun lastDayOfTheMonthSummary() {
        val summary = monthSummary(november, LocalDate.of(2026, 11, 30), 98_740, 140_000)
        assertEquals(1, summary.remainingDays)
        assertEquals(41_260L, summary.dailyAllowanceCents)
    }

    @Test
    fun percentIsRoundedHalfUp() {
        assertEquals(70, percentHalfUp(7_049, 10_000)) // 70,49%
        assertEquals(71, percentHalfUp(7_050, 10_000)) // 70,50%
        assertEquals(0, percentHalfUp(4, 1_000)) // 0,4%
        assertEquals(1, percentHalfUp(5, 1_000)) // 0,5%
        assertEquals(100, percentHalfUp(99_996, 100_000)) // 99,996%
        assertEquals(33, percentHalfUp(1, 3))
        assertEquals(67, percentHalfUp(2, 3))
    }

    @Test
    fun spokenPercentAgreesWithOverBudget() {
        assertEquals(71, spentPercent(98_740, 140_000))
        assertEquals(99, spentPercent(99_996, 100_000)) // 99,996%: not 100, the budget is not reached
        assertEquals(100, spentPercent(100_000, 100_000))
        assertEquals(101, spentPercent(100_300, 100_000)) // 100,3%: over, so not 100
        assertEquals(104, spentPercent(146_240, 140_000))
        assertEquals(0, spentPercent(0, 100_000))
    }

    /** A budget of 0,01 € and the largest expense: the percent stops at Int.MAX_VALUE, the Home does not crash. */
    @Test
    fun hugePercentOverATinyBudgetDoesNotThrow() {
        assertEquals(2_000_000_000, spentPercent(20_000_000, 1)) // 2.000.000.000%: still fits
        assertEquals(Int.MAX_VALUE, spentPercent(99_999_999, 1)) // 9.999.999.900%
        assertEquals(Int.MAX_VALUE, spentPercent(Long.MAX_VALUE / 200, 1))
        val summary = monthSummary(november, LocalDate.of(2026, 11, 15), spentCents = 99_999_999, budgetCents = 1)
        assertEquals(Int.MAX_VALUE, summary.spentPercent)
        assertEquals(1000, summary.spentPermille)
        assertTrue(summary.overBudget)
    }

    @Test
    fun permilleIsRoundedDownAndCapped() {
        assertEquals(999, monthSummary(november, LocalDate.of(2026, 11, 1), 99_999, 100_000).spentPermille)
        assertEquals(1000, monthSummary(november, LocalDate.of(2026, 11, 1), 1_000_000, 100_000).spentPermille)
    }

    @Test
    fun budgetMustBePositive() {
        assertThrows(IllegalArgumentException::class.java) {
            monthSummary(november, LocalDate.of(2026, 11, 1), 0, 0)
        }
    }

    @Test
    fun totalOfExpenses() {
        fun expense(cents: Long) = Expense(1, cents, LocalDate.of(2026, 11, 1), 1, null, null, null, 0)
        assertEquals(0L, totalCents(emptyList()))
        assertEquals(98_740L, totalCents(listOf(expense(98_000), expense(700), expense(40))))
        assertThrows(ArithmeticException::class.java) {
            totalCents(listOf(expense(Long.MAX_VALUE), expense(1)))
        }
    }

    // --- next midnight, for the Home left open across the end of a month ---

    @Test
    fun millisUntilNextDayInTheClockZone() {
        val rome = ZoneId.of("Europe/Rome")
        // 23:59:00 on 30 November in Rome = 22:59:00Z.
        assertEquals(60_000L + NEW_DAY_MARGIN_MILLIS, millisUntilNextDay(Instant.parse("2026-11-30T22:59:00Z"), rome))
        // Exactly midnight: a whole day to the next one.
        assertEquals(86_400_000L + NEW_DAY_MARGIN_MILLIS, millisUntilNextDay(Instant.parse("2026-11-30T23:00:00Z"), rome))
        // The night the clocks go back (25 October 2026) lasts 25 hours.
        assertEquals(
            25 * 3_600_000L + NEW_DAY_MARGIN_MILLIS,
            millisUntilNextDay(Instant.parse("2026-10-24T22:00:00Z"), rome),
        )
    }
}
