package it.pinnella.spicci.data.backup

import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.money.AmountInput
import it.pinnella.spicci.domain.validation.isValidBudgetAmount
import it.pinnella.spicci.domain.validation.normalizeName
import it.pinnella.spicci.domain.validation.normalizeNote

enum class BackupError {
    /** `counts` does not match the number of rows of a table. */
    CountMismatch,
    /** `expensesTotalCents` is not the sum of the expenses, or the sum overflows. */
    TotalMismatch,
    /** Ids are whole numbers from 1 up (0 would make the database pick a new id). */
    IdNotPositive,
    /**
     * An id above [MAX_BACKUP_ID]. The app never gets there; near the end of the Long range the
     * database (AUTOINCREMENT) could not give any new row an id, so no expense could be added.
     */
    IdTooLarge,
    DuplicateId,
    MissingCategory,
    MissingSubcategory,
    /** The subcategory of an expense belongs to another category. */
    SubcategoryOfAnotherCategory,
    MissingPaymentMethod,
    /** An expense of 0, less, or more than the keypad accepts (999.999,99 €). */
    AmountOutOfRange,
    /** A budget of 0, less, or more than the keypad accepts. */
    BudgetOutOfRange,
    /** Two budget values for the same month. */
    DuplicateBudgetMonth,
    /** `colorIndex` outside 0..9. */
    ColorOutOfRange,
    /** A name that is empty or has leading or trailing spaces. */
    InvalidName,
    /** Two active entries with the same name, compared as the app compares them. */
    DuplicateActiveName,
    /** Not exactly one generic electronic method, or an archived one (F25). */
    GenericMethodNotOne,
    /** A note that is empty, on more lines, or with outer spaces: the app never writes one. */
    InvalidNote,
}

/** Largest id accepted: one new row a second for 68 years, still far from the end of a Long. */
const val MAX_BACKUP_ID: Long = Int.MAX_VALUE.toLong()

/** One problem found in the file; [where] points at it, for tests and logs. */
data class BackupIssue(val error: BackupError, val where: String)

/**
 * Checks everything an import needs before touching the database (docs/PIANO-TECNICO.md,
 * section 5, point 4, and docs/sessioni/M4.md). Empty list: the file can replace the data.
 * Tolerated on purpose: unknown icon keys (generic icon) and dates after today.
 */
fun validateBackup(file: BackupFile): List<BackupIssue> = buildList {
    fun issue(error: BackupError, where: String) = add(BackupIssue(error, where))

    // Counts and total.
    val counts = file.counts
    if (counts.categories != file.categories.size) issue(BackupError.CountMismatch, "counts.categories")
    if (counts.subcategories != file.subcategories.size) issue(BackupError.CountMismatch, "counts.subcategories")
    if (counts.paymentMethods != file.paymentMethods.size) issue(BackupError.CountMismatch, "counts.paymentMethods")
    if (counts.budgets != file.budgets.size) issue(BackupError.CountMismatch, "counts.budgets")
    if (counts.expenses != file.expenses.size) issue(BackupError.CountMismatch, "counts.expenses")
    if (expensesTotal(file.expenses) != file.expensesTotalCents) issue(BackupError.TotalMismatch, "expensesTotalCents")

    // Ids.
    fun checkIds(table: String, ids: List<Long>) {
        ids.forEachIndexed { index, id ->
            when {
                id < 1 -> issue(BackupError.IdNotPositive, "$table[$index].id")
                id > MAX_BACKUP_ID -> issue(BackupError.IdTooLarge, "$table[$index].id")
            }
        }
        ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            issue(BackupError.DuplicateId, "$table id $it")
        }
    }
    checkIds("categories", file.categories.map { it.id })
    checkIds("subcategories", file.subcategories.map { it.id })
    checkIds("paymentMethods", file.paymentMethods.map { it.id })
    checkIds("expenses", file.expenses.map { it.id })

    // Names.
    fun checkName(name: String, where: String) {
        if (!isValidName(name)) issue(BackupError.InvalidName, where)
    }
    fun checkActiveNamesDistinct(where: String, activeNames: List<String>) {
        activeNames.groupingBy(::normalizeName).eachCount().filterValues { it > 1 }.keys.forEach {
            issue(BackupError.DuplicateActiveName, "$where \"$it\"")
        }
    }

    // Categories.
    file.categories.forEachIndexed { index, category ->
        checkName(category.name, "categories[$index].name")
        if (category.colorIndex !in 0..9) issue(BackupError.ColorOutOfRange, "categories[$index].colorIndex")
    }
    checkActiveNamesDistinct("categories", file.categories.filterNot { it.archived }.map { it.name })

    // Subcategories.
    val categoryIds = file.categories.map { it.id }.toSet()
    file.subcategories.forEachIndexed { index, subcategory ->
        checkName(subcategory.name, "subcategories[$index].name")
        if (subcategory.categoryId !in categoryIds) issue(BackupError.MissingCategory, "subcategories[$index].categoryId")
    }
    file.subcategories.filterNot { it.archived }.groupBy { it.categoryId }.forEach { (categoryId, active) ->
        checkActiveNamesDistinct("subcategories of category $categoryId", active.map { it.name })
    }

    // Payment methods.
    file.paymentMethods.forEachIndexed { index, method -> checkName(method.name, "paymentMethods[$index].name") }
    checkActiveNamesDistinct("paymentMethods", file.paymentMethods.filterNot { it.archived }.map { it.name })
    val generic = file.paymentMethods.filter { it.type == PaymentMethodType.ElectronicGeneric }
    if (generic.size != 1 || generic.single().archived) issue(BackupError.GenericMethodNotOne, "paymentMethods")

    // Budgets.
    file.budgets.forEachIndexed { index, budget ->
        if (!isValidBudgetAmount(budget.amountCents)) issue(BackupError.BudgetOutOfRange, "budgets[$index].amountCents")
    }
    file.budgets.groupingBy { it.validFrom }.eachCount().filterValues { it > 1 }.keys.forEach {
        issue(BackupError.DuplicateBudgetMonth, "budgets $it")
    }

    // Expenses.
    val subcategoryOwner = file.subcategories.associate { it.id to it.categoryId }
    val methodIds = file.paymentMethods.map { it.id }.toSet()
    file.expenses.forEachIndexed { index, expense ->
        val at = "expenses[$index]"
        if (expense.amountCents < 1 || expense.amountCents > AmountInput.MAX_CENTS) {
            issue(BackupError.AmountOutOfRange, "$at.amountCents")
        }
        if (expense.categoryId !in categoryIds) issue(BackupError.MissingCategory, "$at.categoryId")
        expense.subcategoryId?.let { subId ->
            val owner = subcategoryOwner[subId]
            when {
                owner == null -> issue(BackupError.MissingSubcategory, "$at.subcategoryId")
                owner != expense.categoryId -> issue(BackupError.SubcategoryOfAnotherCategory, "$at.subcategoryId")
            }
        }
        expense.paymentMethodId?.let { if (it !in methodIds) issue(BackupError.MissingPaymentMethod, "$at.paymentMethodId") }
        expense.note?.let { if (normalizeNote(it) != it) issue(BackupError.InvalidNote, "$at.note") }
    }
}

/** Sum of the expenses in cents, or null if it overflows a Long. */
fun expensesTotal(expenses: List<BackupExpense>): Long? = try {
    expenses.fold(0L) { total, expense -> Math.addExact(total, expense.amountCents) }
} catch (e: ArithmeticException) {
    null
}

/** As the app stores names: not empty, trimmed (see CategoryRepository). */
private fun isValidName(name: String): Boolean = name.isNotEmpty() && name == name.trim()
