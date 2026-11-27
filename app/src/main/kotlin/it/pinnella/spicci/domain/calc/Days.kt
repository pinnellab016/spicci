package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import java.time.YearMonth

/** From the first to the last day of the month, both included. */
fun YearMonth.dayRange(): ClosedRange<LocalDate> = atDay(1)..atEndOfMonth()

/** The expenses of one day and their total. */
data class DayGroup(
    val date: LocalDate,
    val totalCents: Long,
    val expenses: List<Expense>,
)

/**
 * Groups expenses by day: most recent day first; within a day, most recently created first
 * (then the higher id, for expenses created in the same millisecond).
 */
fun groupByDay(expenses: List<Expense>): List<DayGroup> =
    expenses
        .groupBy { it.date }
        .toSortedMap(reverseOrder())
        .map { (date, dayExpenses) ->
            DayGroup(
                date = date,
                totalCents = dayExpenses.fold(0L) { sum, expense -> Math.addExact(sum, expense.amountCents) },
                expenses = dayExpenses.sortedWith(
                    compareByDescending<Expense> { it.createdAt }.thenByDescending { it.id },
                ),
            )
        }
