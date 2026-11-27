package it.pinnella.spicci.domain.validation

import java.time.LocalDate
import java.util.Locale

/** What the New expense screen has collected so far (M1: amount, date, category). */
data class ExpenseDraft(
    val amountCents: Long?,
    val date: LocalDate,
    val categoryId: Long?,
)

enum class ExpenseError {
    /** No amount, or an amount not greater than zero. */
    AmountNotPositive,
    CategoryMissing,
    /** Dates after today cannot be saved (docs/SPEC.md, rule 10). */
    DateInFuture,
}

/** Empty set when the draft can be saved. */
fun validateExpenseDraft(draft: ExpenseDraft, today: LocalDate): Set<ExpenseError> = buildSet {
    if (draft.amountCents == null || draft.amountCents <= 0) add(ExpenseError.AmountNotPositive)
    if (draft.categoryId == null) add(ExpenseError.CategoryMissing)
    if (draft.date.isAfter(today)) add(ExpenseError.DateInFuture)
}

/**
 * True when [name] does not clash with any of [activeNames]. The comparison ignores case and
 * leading or trailing spaces (docs/SPEC.md, "Nomi unici"). Blank names are checked by the caller.
 */
fun isNameAvailable(name: String, activeNames: List<String>): Boolean {
    val wanted = normalizeName(name)
    return activeNames.none { normalizeName(it) == wanted }
}

/** Trimmed and lower case with Italian rules: the form used to compare names. */
fun normalizeName(name: String): String = name.trim().lowercase(ITALIAN)

private val ITALIAN: Locale = Locale.ITALIAN
