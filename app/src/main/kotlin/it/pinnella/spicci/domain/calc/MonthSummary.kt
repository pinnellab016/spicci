package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import java.time.YearMonth

/**
 * Budget of [month] (docs/SPEC.md, rule 4): the latest value whose first month of validity is
 * [month] or earlier. Null when no such value exists, so later budgets never reach back in time.
 */
fun budgetFor(month: YearMonth, budgets: List<Budget>): Long? =
    budgets.filter { it.validFrom <= month }.maxByOrNull { it.validFrom }?.amountCents

/**
 * Days left in [month], today INCLUDED: on day 15 of a 30-day month 16 days are left, on the
 * last day 1. A past month has 0 left; a month after today's (a clock moved back) has all of them.
 */
fun remainingDays(month: YearMonth, today: LocalDate): Int {
    val current = YearMonth.from(today)
    return when {
        month < current -> 0
        month > current -> month.lengthOfMonth()
        else -> month.lengthOfMonth() - today.dayOfMonth + 1
    }
}

/**
 * F11, rule 11: what is left per day, the residual divided by the days left (today included),
 * rounded DOWN to the cent. Null in a past month and when over budget (negative residual).
 * A residual of exactly zero gives 0. On the last day it equals the residual.
 */
fun dailyAllowance(residualCents: Long, month: YearMonth, today: LocalDate): Long? {
    val days = remainingDays(month, today)
    if (days == 0 || residualCents < 0) return null
    // Both are non-negative here, so integer division is the rounding down.
    return residualCents / days
}

/** Sum of the amounts, with an exception instead of a silent overflow. */
fun totalCents(expenses: List<Expense>): Long =
    expenses.fold(0L) { sum, expense -> Math.addExact(sum, expense.amountCents) }

/** What the Home shows about the budget of one month. */
data class MonthSummary(
    val spentCents: Long,
    /** Null when the month has no budget: the Home then shows only what was spent. */
    val budgetCents: Long?,
    /** Budget minus spent; negative when over budget. Null without a budget. */
    val residualCents: Long?,
    /** Rule 12: only when spent is GREATER than the budget, not equal. */
    val overBudget: Boolean,
    /** A month before today's: no days and no allowance. */
    val isPast: Boolean,
    /** Days left, today included. Null in a past month. */
    val remainingDays: Int?,
    /** Null in a past month, when over budget and without a budget. */
    val dailyAllowanceCents: Long?,
    /** Share of the budget spent, for the progress bar: 0..1000, full from 100% on. Null without a budget. */
    val spentPermille: Int?,
    /**
     * Share of the budget spent in percent, read aloud with the bar: rounded half up, NOT capped (104 when
     * 4% over), but never 100 unless spent equals the budget, so it always agrees with "superato" (99 at
     * 99,96%, 101 at 100,3%). Null without a budget.
     */
    val spentPercent: Int?,
)

fun monthSummary(month: YearMonth, today: LocalDate, spentCents: Long, budgetCents: Long?): MonthSummary {
    require(spentCents >= 0) { "Spent cannot be negative: $spentCents" }
    require(budgetCents == null || budgetCents > 0) { "Budget must be positive: $budgetCents" }
    val isPast = month < YearMonth.from(today)
    val residual = budgetCents?.let { Math.subtractExact(it, spentCents) }
    return MonthSummary(
        spentCents = spentCents,
        budgetCents = budgetCents,
        residualCents = residual,
        overBudget = budgetCents != null && spentCents > budgetCents,
        isPast = isPast,
        remainingDays = if (isPast) null else remainingDays(month, today),
        dailyAllowanceCents = residual?.let { dailyAllowance(it, month, today) },
        spentPermille = budgetCents?.let { minOf(1000L, Math.multiplyExact(spentCents, 1000L) / it).toInt() },
        spentPercent = budgetCents?.let { spentPercent(spentCents, it) },
    )
}

internal fun spentPercent(spentCents: Long, budgetCents: Long): Int {
    val rounded = percentHalfUp(spentCents, budgetCents)
    return when {
        spentCents < budgetCents -> minOf(rounded, 99)
        spentCents > budgetCents -> maxOf(rounded, 101)
        else -> 100
    }
}

/** [part] / [whole] in percent, rounded half up with integers only. Both non-negative, [whole] > 0. */
internal fun percentHalfUp(part: Long, whole: Long): Int {
    val scaled = Math.multiplyExact(part, 200L) / whole // twice the percent, rounded down
    return Math.toIntExact((scaled + 1) / 2)
}
