package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.DayCategoryTotal
import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import java.time.YearMonth

// Reports (F12, F13, F14). Every sum starts from the totals per (day, category) of one query
// (docs/PIANO-TECNICO.md, section 4), the same the Home reads: Home and reports agree by construction.
// No function here looks at "archived": archived categories count in every total (rule 9).

/** Rule 3: what was spent, the sum of every total given. */
fun spentCents(totals: List<DayCategoryTotal>): Long =
    totals.fold(0L) { sum, total -> Math.addExact(sum, total.amountCents) }

/** Totals of [month] only, from totals that may cover a longer range. */
fun totalsIn(month: YearMonth, totals: List<DayCategoryTotal>): List<DayCategoryTotal> =
    totals.filter { YearMonth.from(it.date) == month }

fun totalsByCategory(totals: List<DayCategoryTotal>): Map<Long, Long> =
    totals.groupingBy { it.categoryId }.fold(0L) { sum, total -> Math.addExact(sum, total.amountCents) }

fun totalsByDay(totals: List<DayCategoryTotal>): Map<LocalDate, Long> =
    totals.groupingBy { it.date }.fold(0L) { sum, total -> Math.addExact(sum, total.amountCents) }

fun totalsByMonth(totals: List<DayCategoryTotal>): Map<YearMonth, Long> =
    totals.groupingBy { YearMonth.from(it.date) }.fold(0L) { sum, total -> Math.addExact(sum, total.amountCents) }

/**
 * Rule 6: share of [totalCents] in whole percent, simple rounding (half up). Never "corrected": the
 * shares of a month need not add up to 100. A share that is not zero but rounds to 0 is shown as
 * "<1%" (see [CategoryShare.belowOnePercent]).
 */
fun percentRounded(partCents: Long, totalCents: Long): Int {
    require(totalCents > 0) { "Total must be positive: $totalCents" }
    require(partCents in 0..totalCents) { "Part $partCents outside 0..$totalCents" }
    return percentHalfUp(partCents, totalCents)
}

/** One row of the Categorie report. */
data class CategoryShare(
    val categoryId: Long,
    val amountCents: Long,
    /** Rule 6, rounded half up; 0 for a share below 0,5%. */
    val percent: Int,
) {
    /** Rule 6: an amount that rounds to 0% is shown as "<1%", never as "0%". */
    val belowOnePercent: Boolean get() = amountCents > 0 && percent == 0
}

/**
 * F12: the categories with expenses in the month, by amount (highest first); same amount: by
 * [positions] (archived categories keep their old position, so ties end with the id). Categories
 * without expenses are left out. A month without expenses gives an empty list.
 */
fun categoryBreakdown(totalsByCategory: Map<Long, Long>, positions: Map<Long, Int>): List<CategoryShare> {
    val spent = totalsByCategory.filterValues { it > 0 }
    val total = spent.values.fold(0L) { sum, cents -> Math.addExact(sum, cents) }
    return spent.entries
        .sortedWith(byAmountThenPosition(positions, { it.value }, { it.key }))
        .map { (id, cents) -> CategoryShare(id, cents, percentRounded(cents, total)) }
}

/** One point of the Andamento curve: what was spent from day 1 to [day] included. */
data class DayPoint(val day: Int, val cumulativeCents: Long)

/**
 * F13: spending added up day by day. A past month covers every day. The current month stops at
 * today, and expenses dated after today (rule 10: an import, a time zone change) are added to
 * today's point, so the curve ends on what the Home shows as spent. In a month after today's (a
 * clock moved back) everything is in the future: a single point, day 1, with the whole month.
 * [dailyTotals] must all fall in [month].
 */
fun cumulativeByDay(month: YearMonth, dailyTotals: Map<LocalDate, Long>, today: LocalDate): List<DayPoint> {
    require(dailyTotals.keys.all { YearMonth.from(it) == month }) { "Totals outside $month" }
    val current = YearMonth.from(today)
    val lastDay = when {
        month < current -> month.lengthOfMonth()
        month == current -> today.dayOfMonth
        else -> 1
    }
    val byDay = LongArray(lastDay + 1)
    dailyTotals.forEach { (date, cents) ->
        val day = minOf(date.dayOfMonth, lastDay)
        byDay[day] = Math.addExact(byDay[day], cents)
    }
    var running = 0L
    return (1..lastDay).map { day ->
        running = Math.addExact(running, byDay[day])
        DayPoint(day, running)
    }
}

/**
 * Rule 5: the budget spent at an even pace by the end of [dayOfMonth], budget × day ÷ days in the
 * month, rounded to the nearest cent (half up). Day 15 of 30 with 1.400,00 € gives 700,00 €.
 */
fun uniformPaceCents(budgetCents: Long, dayOfMonth: Int, daysInMonth: Int): Long {
    require(budgetCents > 0) { "Budget must be positive: $budgetCents" }
    require(daysInMonth in 28..31) { "Days in month: $daysInMonth" }
    require(dayOfMonth in 1..daysInMonth) { "Day $dayOfMonth outside 1..$daysInMonth" }
    val twice = Math.multiplyExact(Math.multiplyExact(budgetCents, dayOfMonth.toLong()), 2L) / daysInMonth
    return (twice + 1) / 2
}

/** One bar of the Mesi report. */
data class MonthBar(
    val month: YearMonth,
    val totalCents: Long,
    /** The budget of this month (rule 4); null when it had none: no budget mark on the bar. */
    val budgetCents: Long?,
    /** Rule 8: the current month, not over yet. */
    val partial: Boolean,
) {
    /** Rule 12: only when the total is GREATER than the budget. */
    val overBudget: Boolean get() = budgetCents != null && totalCents > budgetCents

    /** Total minus budget: positive above the budget, negative below. Null without a budget. */
    val differenceFromBudgetCents: Long? get() = budgetCents?.let { Math.subtractExact(totalCents, it) }
}

/**
 * F14: the 12 months up to [current] (the month of today), oldest first, across the year end when
 * needed (December to November). Each bar has the budget of its own month, so a budget changed
 * later never alters a past bar (criterion 6). Months without expenses have total 0.
 */
fun monthlyComparison(current: YearMonth, totalsByMonth: Map<YearMonth, Long>, budgets: List<Budget>): List<MonthBar> =
    (11 downTo 0).map { back ->
        val month = current.minusMonths(back.toLong())
        MonthBar(
            month = month,
            totalCents = totalsByMonth[month] ?: 0L,
            budgetCents = budgetFor(month, budgets),
            partial = month == current,
        )
    }

/**
 * The month chosen in the Mesi report (docs/SPEC.md, "Chiarimenti"): the one tapped if it is one of the 12
 * bars, otherwise the last month that is over (October in November, whatever the tapped month was).
 */
fun comparisonSelection(picked: YearMonth?, current: YearMonth): YearMonth =
    if (picked != null && picked <= current && picked >= current.minusMonths(11)) picked else current.minusMonths(1)

/** Rule 7: change of one category from the month before, in euro. */
data class CategoryDelta(
    val categoryId: Long,
    val currentCents: Long,
    val previousCents: Long,
) {
    /** Positive when spending went up. Always shown with its sign, + or −. */
    val deltaCents: Long get() = Math.subtractExact(currentCents, previousCents)

    /** No difference: shown as "invariato". */
    val unchanged: Boolean get() = deltaCents == 0L
}

/**
 * F14: the categories with expenses in the chosen month or in the one before, by amount of the
 * chosen month (highest first; same amount: by [positions], then id). No percentages (rule 7).
 * Whether the chosen month is partial (rule 8) is told by its [MonthBar].
 */
fun categoryDeltas(current: Map<Long, Long>, previous: Map<Long, Long>, positions: Map<Long, Int>): List<CategoryDelta> {
    val ids = (current.filterValues { it > 0 }.keys + previous.filterValues { it > 0 }.keys)
    return ids
        .map { CategoryDelta(it, current[it] ?: 0L, previous[it] ?: 0L) }
        .sortedWith(byAmountThenPosition(positions, { it.currentCents }, { it.categoryId }))
}

/** One subcategory in Spese di categoria; [subcategoryId] null is "Senza sottocategoria". */
data class SubcategoryTotal(val subcategoryId: Long?, val amountCents: Long)

/**
 * Spese di categoria (F12): the subcategories with expenses (archived included) by amount, highest
 * first (same amount: by [positions], then id), and "Senza sottocategoria" last when some expense
 * has none. The amounts add up to the total of the category.
 */
fun subcategoryTotals(expenses: List<Expense>, positions: Map<Long, Int>): List<SubcategoryTotal> {
    val sums = expenses.groupingBy { it.subcategoryId }.fold(0L) { sum, expense -> Math.addExact(sum, expense.amountCents) }
    val named = sums.entries
        .mapNotNull { (id, cents) -> id?.let { SubcategoryTotal(it, cents) } }
        .sortedWith(byAmountThenPosition(positions, { it.amountCents }, { checkNotNull(it.subcategoryId) }))
    val without = sums[null]?.let { SubcategoryTotal(null, it) }
    return named + listOfNotNull(without)
}

/** Highest amount first; same amount: lower position, then lower id. An unknown id goes after the known ones. */
private fun <T> byAmountThenPosition(positions: Map<Long, Int>, amount: (T) -> Long, id: (T) -> Long): Comparator<T> =
    compareByDescending<T>(amount)
        .thenBy { positions[id(it)] ?: Int.MAX_VALUE }
        .thenBy(id)
