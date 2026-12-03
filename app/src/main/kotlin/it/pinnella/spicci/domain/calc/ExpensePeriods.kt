package it.pinnella.spicci.domain.calc

import java.time.LocalDate
import java.time.YearMonth

/** Number of expenses dated [day]. The database groups by day; the months and years are built here. */
data class DayCount(val day: LocalDate, val count: Int)

data class MonthCount(val month: YearMonth, val count: Int)

data class YearCount(val year: Int, val count: Int)

/** What "Elimina spese" (F21) offers: the months and years that really have expenses, newest first. */
data class ExpensePeriods(
    val total: Int,
    val months: List<MonthCount>,
    val years: List<YearCount>,
) {
    companion object {
        val Empty = ExpensePeriods(total = 0, months = emptyList(), years = emptyList())
    }
}

fun expensePeriods(days: List<DayCount>): ExpensePeriods {
    val real = days.filter { it.count > 0 }
    return ExpensePeriods(
        total = real.sumOf { it.count },
        months = real.groupBy { YearMonth.from(it.day) }
            .map { (month, rows) -> MonthCount(month, rows.sumOf { it.count }) }
            .sortedByDescending { it.month },
        years = real.groupBy { it.day.year }
            .map { (year, rows) -> YearCount(year, rows.sumOf { it.count }) }
            .sortedByDescending { it.year },
    )
}

/** The span of expenses F21 deletes. Only expenses: categories, subcategories, methods and budgets stay. */
sealed interface DeletionPeriod {
    data class Month(val month: YearMonth) : DeletionPeriod
    data class Year(val year: Int) : DeletionPeriod
    data object All : DeletionPeriod
}

/** First and last day (epoch days, both included) of [this]; for [DeletionPeriod.All] every possible day. */
fun DeletionPeriod.epochDayRange(): LongRange = when (this) {
    is DeletionPeriod.Month -> month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay()
    is DeletionPeriod.Year -> LocalDate.of(year, 1, 1).toEpochDay()..LocalDate.of(year, 12, 31).toEpochDay()
    DeletionPeriod.All -> Long.MIN_VALUE..Long.MAX_VALUE
}

/** The word to type before the whole archive is deleted. */
const val DELETE_ALL_WORD = "ELIMINA"

fun isDeleteAllConfirmed(typed: String): Boolean = typed.trim().equals(DELETE_ALL_WORD, ignoreCase = true)
