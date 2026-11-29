package it.pinnella.spicci.domain.validation

import it.pinnella.spicci.domain.money.AmountInput
import java.time.LocalDate
import java.util.Locale

/** What the expense editor has collected so far. Optional fields are null when not given. */
data class ExpenseDraft(
    val amountCents: Long?,
    val date: LocalDate,
    val categoryId: Long?,
    val subcategoryId: Long? = null,
    val paymentMethodId: Long? = null,
    /** Free text; the repository stores it through [normalizeNote] (one line, null when blank). */
    val note: String? = null,
)

enum class ExpenseError {
    /** No amount, or an amount not greater than zero. */
    AmountNotPositive,
    CategoryMissing,
    /** Dates after today cannot be saved (docs/SPEC.md, rule 10). */
    DateInFuture,
    /** The subcategory belongs to another category (docs/SPEC.md, "Modello dati"). */
    SubcategoryNotInCategory,
}

/**
 * Empty set when the draft can be saved. [subcategoryOwnerId] is the category the chosen
 * subcategory belongs to (null when no subcategory is chosen or it does not exist).
 */
fun validateExpenseDraft(
    draft: ExpenseDraft,
    today: LocalDate,
    subcategoryOwnerId: Long? = null,
): Set<ExpenseError> = buildSet {
    if (draft.amountCents == null || draft.amountCents <= 0) add(ExpenseError.AmountNotPositive)
    if (draft.categoryId == null) add(ExpenseError.CategoryMissing)
    if (draft.date.isAfter(today)) add(ExpenseError.DateInFuture)
    if (draft.subcategoryId != null && (subcategoryOwnerId == null || subcategoryOwnerId != draft.categoryId)) {
        add(ExpenseError.SubcategoryNotInCategory)
    }
}

/**
 * The note as stored: one line (line breaks become spaces), outer spaces removed, and null
 * when nothing is left.
 */
fun normalizeNote(text: String?): String? =
    text?.replace(LINE_BREAKS, " ")?.trim()?.takeIf { it.isNotEmpty() }

private val LINE_BREAKS = Regex("[\r\n\u2028\u2029]+")

/**
 * True when [name] does not clash with any of [activeNames]. The comparison ignores case and
 * leading or trailing spaces (docs/SPEC.md, "Nomi unici"). Blank names are checked by the caller.
 */
fun isNameAvailable(name: String, activeNames: List<String>): Boolean {
    val wanted = normalizeName(name)
    return activeNames.none { normalizeName(it) == wanted }
}

/** True when no two names clash with each other under the [isNameAvailable] rule. */
fun areNamesDistinct(names: List<String>): Boolean = names.map(::normalizeName).toSet().size == names.size

/** Trimmed and lower case with Italian rules: the form used to compare names. */
fun normalizeName(name: String): String = name.trim().lowercase(ITALIAN)

private val ITALIAN: Locale = Locale.ITALIAN

/**
 * F10: a budget is greater than zero and no larger than what the keypad accepts
 * ([AmountInput.MAX_CENTS]). Null (nothing typed) is not valid.
 */
fun isValidBudgetAmount(cents: Long?): Boolean =
    cents != null && cents > 0 && cents <= AmountInput.MAX_CENTS
