package it.pinnella.spicci.ui.components

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// Date texts of the mockups. The app speaks Italian only, so the locale is fixed.

private val Italian: Locale = Locale.ITALIAN
private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Italian)
private val MonthTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", Italian)
private val LongDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Italian)

/** Abbreviated, lower case: "dom 15 nov". */
fun formatShortDate(date: LocalDate): String = ShortDate.format(date)

/** Full date, lower case: "3 novembre 2026" (Backup). */
fun formatLongDate(date: LocalDate): String = LongDate.format(date)

/** Home title: "Novembre 2026". */
fun formatMonthTitle(month: YearMonth): String =
    MonthTitle.format(month).replaceFirstChar { it.titlecase(Italian) }

/** Milliseconds in a day, for the Material date picker, which works on UTC midnights. */
const val MILLIS_PER_DAY: Long = 86_400_000L

/** UTC midnight of [date], as the date picker expects. Pure arithmetic: no time zone involved. */
fun LocalDate.toPickerMillis(): Long = toEpochDay() * MILLIS_PER_DAY

/** The calendar day the date picker selected. Pure arithmetic: no time zone involved. */
fun pickerMillisToDate(utcMillis: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(utcMillis, MILLIS_PER_DAY))

/** Month inside a sentence, lower case: "novembre 2026". */
fun formatMonthInSentence(month: YearMonth): String = MonthTitle.format(month)

private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Italian)
private val MonthShort: DateTimeFormatter = DateTimeFormatter.ofPattern("LLL", Italian)

/** Day and month, lower case: "15 nov" (Spese di categoria). */
fun formatDayMonth(date: LocalDate): String = DayMonth.format(date)

/** Three letters, lower case: "ott" (the axis of the Mesi chart). */
fun formatMonthShort(month: YearMonth): String = MonthShort.format(month)

/** Month name alone, lower case: "ottobre". */
fun formatMonthName(month: YearMonth): String = month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Italian)

/** Month name with a capital: "Ottobre" (titles of the reports). */
fun formatMonthNameCapitalized(month: YearMonth): String = formatMonthName(month).replaceFirstChar { it.titlecase(Italian) }
