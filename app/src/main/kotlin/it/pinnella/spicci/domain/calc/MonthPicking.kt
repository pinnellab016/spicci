package it.pinnella.spicci.domain.calc

import java.time.LocalDate
import java.time.YearMonth

/**
 * F22: what the month picker offers. Years from the one of the oldest expense (by its date) to the current one;
 * months up to the current one, never after (as the arrows: F5). Without expenses, only the current year.
 */
data class MonthPickerRange(val firstYear: Int, val current: YearMonth) {
    val years: IntRange get() = minOf(firstYear, current.year)..current.year

    fun canPick(month: YearMonth): Boolean = month <= current && month.year in years
}

fun monthPickerRange(firstExpense: LocalDate?, today: LocalDate): MonthPickerRange {
    val current = YearMonth.from(today)
    return MonthPickerRange(firstYear = minOf(firstExpense?.year ?: current.year, current.year), current = current)
}

/**
 * The value kept for a month picked by the user (arrows, swipe or picker): null means "follow today", so the
 * current month (or a later one, never offered) is not stored and the screen moves on by itself at month end.
 */
fun pickedMonthKey(month: YearMonth, current: YearMonth): String? = if (month >= current) null else month.toString()
