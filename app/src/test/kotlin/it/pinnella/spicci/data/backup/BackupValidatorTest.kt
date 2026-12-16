package it.pinnella.spicci.data.backup

import it.pinnella.spicci.domain.model.PaymentMethodType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

    private val sample = sampleBackup()

    private fun errorsOf(file: BackupFile): Set<BackupError> = validateBackup(file).map { it.error }.toSet()

    private fun assertRefused(expected: BackupError, file: BackupFile) {
        val errors = errorsOf(file)
        assertTrue("Expected $expected, got $errors", expected in errors)
    }

    private fun BackupFile.expense(index: Int, change: (BackupExpense) -> BackupExpense) =
        copy(expenses = expenses.mapIndexed { i, e -> if (i == index) change(e) else e }).withCountsAndTotal()

    private fun BackupFile.category(index: Int, change: (BackupCategory) -> BackupCategory) =
        copy(categories = categories.mapIndexed { i, c -> if (i == index) change(c) else c }).withCountsAndTotal()

    @Test
    fun sampleIsValid() {
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample))
    }

    @Test
    fun fileWithoutExpensesIsValid() {
        assertEquals(emptyList<BackupIssue>(), validateBackup(emptyBackup()))
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.copy(expenses = emptyList()).withCountsAndTotal()))
    }

    // --- Counts and total ---

    @Test
    fun countsMustMatch() {
        val c = sample.counts
        assertRefused(BackupError.CountMismatch, sample.copy(counts = c.copy(categories = c.categories + 1)))
        assertRefused(BackupError.CountMismatch, sample.copy(counts = c.copy(subcategories = c.subcategories - 1)))
        assertRefused(BackupError.CountMismatch, sample.copy(counts = c.copy(paymentMethods = 0)))
        assertRefused(BackupError.CountMismatch, sample.copy(counts = c.copy(budgets = 99)))
        assertRefused(BackupError.CountMismatch, sample.copy(counts = c.copy(expenses = c.expenses + 1)))
    }

    @Test
    fun totalMustMatch() {
        assertRefused(BackupError.TotalMismatch, sample.copy(expensesTotalCents = sample.expensesTotalCents + 1))
        assertRefused(BackupError.TotalMismatch, sample.copy(expensesTotalCents = 0))
    }

    /** The total is summed with overflow check: Long.MAX_VALUE wrapping around would match a wrong total. */
    @Test
    fun totalOverflowIsRefused() {
        val huge = List(3) { i -> sample.expenses[0].copy(id = 100L + i, amountCents = Long.MAX_VALUE / 2) }
        val file = sample.copy(expenses = huge).withCountsAndTotal() // the plain sum wraps around
        assertRefused(BackupError.TotalMismatch, file)
        assertEquals(null, expensesTotal(huge))
    }

    // --- Ids and references ---

    @Test
    fun duplicateIdsAreRefused() {
        assertRefused(BackupError.DuplicateId, sample.expense(1) { it.copy(id = 1) })
        assertRefused(BackupError.DuplicateId, sample.category(1) { it.copy(id = 1) })
        assertRefused(
            BackupError.DuplicateId,
            sample.copy(subcategories = sample.subcategories + sample.subcategories[0].copy(name = "Altro")).withCountsAndTotal(),
        )
        assertRefused(
            BackupError.DuplicateId,
            sample.copy(paymentMethods = sample.paymentMethods + sample.paymentMethods[0].copy(name = "Altro")).withCountsAndTotal(),
        )
    }

    @Test
    fun idsStartFromOne() {
        assertRefused(BackupError.IdNotPositive, sample.expense(0) { it.copy(id = 0) })
        assertRefused(BackupError.IdNotPositive, sample.expense(0) { it.copy(id = -5) })
    }

    /** Near the end of a Long no new row could get an id: adding an expense would fail. */
    @Test
    fun idsStopAtTheLargestTheAppCouldReach() {
        assertTrue(validateBackup(sample.expense(0) { it.copy(id = MAX_BACKUP_ID) }).isEmpty())
        assertRefused(BackupError.IdTooLarge, sample.expense(0) { it.copy(id = MAX_BACKUP_ID + 1) })
        assertRefused(BackupError.IdTooLarge, sample.expense(0) { it.copy(id = Long.MAX_VALUE) })
        assertRefused(BackupError.IdTooLarge, sample.category(0) { it.copy(id = Long.MAX_VALUE) })
    }

    @Test
    fun missingReferencesAreRefused() {
        assertRefused(BackupError.MissingCategory, sample.expense(0) { it.copy(categoryId = 42) })
        assertRefused(BackupError.MissingSubcategory, sample.expense(0) { it.copy(subcategoryId = 42) })
        assertRefused(BackupError.MissingPaymentMethod, sample.expense(0) { it.copy(paymentMethodId = 42) })
        assertRefused(
            BackupError.MissingCategory,
            sample.copy(subcategories = sample.subcategories.map { if (it.id == 1L) it.copy(categoryId = 42) else it }),
        )
    }

    @Test
    fun subcategoryOfAnotherCategoryIsRefused() {
        // Subcategory 2 (Cinema) belongs to category 2, not 1.
        assertRefused(BackupError.SubcategoryOfAnotherCategory, sample.expense(0) { it.copy(categoryId = 1, subcategoryId = 2) })
    }

    // --- Amounts ---

    @Test
    fun expenseAmountsBetweenOneCentAndTheKeypadLimit() {
        for (amount in listOf(0L, -1L, -1_250L, 100_000_000L, Long.MAX_VALUE)) {
            assertRefused(BackupError.AmountOutOfRange, sample.expense(0) { it.copy(amountCents = amount) })
        }
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.expense(0) { it.copy(amountCents = 1) }))
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.expense(0) { it.copy(amountCents = 99_999_999) }))
    }

    @Test
    fun budgetsBetweenOneCentAndTheKeypadLimit() {
        for (amount in listOf(0L, -100L, 100_000_000L)) {
            val file = sample.copy(budgets = sample.budgets.map { if (it.validFrom == YearMonth.of(2026, 11)) it.copy(amountCents = amount) else it })
            assertRefused(BackupError.BudgetOutOfRange, file)
        }
    }

    @Test
    fun oneBudgetPerMonth() {
        val file = sample.copy(budgets = sample.budgets + BackupBudget(YearMonth.of(2026, 11), 120_000)).withCountsAndTotal()
        assertRefused(BackupError.DuplicateBudgetMonth, file)
    }

    // --- Categories, names, notes ---

    @Test
    fun colorIndexZeroToNine() {
        assertRefused(BackupError.ColorOutOfRange, sample.category(0) { it.copy(colorIndex = 10) })
        assertRefused(BackupError.ColorOutOfRange, sample.category(0) { it.copy(colorIndex = -1) })
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.category(0) { it.copy(colorIndex = 9) }))
    }

    @Test
    fun activeNamesAreUniqueAsTheAppComparesThem() {
        // "svago" clashes with the active "Svago" (case ignored); the archived "Svago" does not count.
        assertRefused(BackupError.DuplicateActiveName, sample.category(0) { it.copy(name = "SVAGO") })
        val methods = sample.paymentMethods + BackupPaymentMethod(id = 9, name = "carta", type = PaymentMethodType.Electronic, position = 5, archived = false)
        assertRefused(BackupError.DuplicateActiveName, sample.copy(paymentMethods = methods).withCountsAndTotal())
        val subs = sample.subcategories + BackupSubcategory(id = 9, categoryId = 2, name = "cinema", position = 5, archived = false)
        assertRefused(BackupError.DuplicateActiveName, sample.copy(subcategories = subs).withCountsAndTotal())
    }

    @Test
    fun sameNameIsAllowedWhenArchivedOrInAnotherCategory() {
        val archivedMethod = sample.paymentMethods + BackupPaymentMethod(id = 9, name = "Carta", type = PaymentMethodType.Electronic, position = 5, archived = true)
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.copy(paymentMethods = archivedMethod).withCountsAndTotal()))
        // "Cinema" under Alimentari as well as under Svago.
        val subs = sample.subcategories + BackupSubcategory(id = 9, categoryId = 1, name = "Cinema", position = 5, archived = false)
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.copy(subcategories = subs).withCountsAndTotal()))
    }

    @Test
    fun namesAreNotEmptyAndTrimmed() {
        for (name in listOf("", " ", " Svago2", "Svago2 ", "Svago2\n", "\tSvago2")) {
            assertRefused(BackupError.InvalidName, sample.category(0) { it.copy(name = name) })
        }
        val method = sample.paymentMethods.map { if (it.id == 1L) it.copy(name = "Contanti ") else it }
        assertRefused(BackupError.InvalidName, sample.copy(paymentMethods = method))
        val sub = sample.subcategories.map { if (it.id == 1L) it.copy(name = "") else it }
        assertRefused(BackupError.InvalidName, sample.copy(subcategories = sub))
    }

    @Test
    fun notesAreAbsentOrOnOneTrimmedLine() {
        for (note in listOf("Pane\nlatte", "Pane\r\nlatte", "Pane latte", "", " ", " Pane", "Pane ")) {
            assertRefused(BackupError.InvalidNote, sample.expense(0) { it.copy(note = note) })
        }
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample.expense(0) { it.copy(note = null) }))
    }

    // --- Tolerated on purpose ---

    @Test
    fun futureDatesAndUnknownIconsAreTolerated() {
        val file = sample
            .expense(0) { it.copy(date = LocalDate.of(2099, 12, 31)) }
            .category(0) { it.copy(iconKey = "") }
        assertEquals(emptyList<BackupIssue>(), validateBackup(file))
    }

    @Test
    fun everyProblemIsListed() {
        val file = sample
            .expense(0) { it.copy(amountCents = 0, note = "a\nb") }
            .category(0) { it.copy(colorIndex = 12) }
        assertEquals(
            setOf(BackupError.AmountOutOfRange, BackupError.InvalidNote, BackupError.ColorOutOfRange),
            errorsOf(file),
        )
    }

    // --- Payment groups (F25) ---

    private fun withMethods(change: (List<BackupPaymentMethod>) -> List<BackupPaymentMethod>) =
        sample.copy(paymentMethods = change(sample.paymentMethods)).withCountsAndTotal()

    @Test
    fun theGenericMethodMustBeOneAndActive() {
        assertRefused(BackupError.GenericMethodNotOne, withMethods { it - GenericMethod })
        assertRefused(BackupError.GenericMethodNotOne, withMethods { it - GenericMethod + GenericMethod.copy(archived = true) })
        assertRefused(BackupError.GenericMethodNotOne, withMethods { it + GenericMethod.copy(id = 9, name = "Altro elettronico") })
        assertRefused(BackupError.GenericMethodNotOne, withMethods { it + GenericMethod.copy(id = 9, archived = true) })
    }

    @Test
    fun aFileWithoutCashMethodsIsValid() {
        val file = withMethods { methods -> methods.map { if (it.type == PaymentMethodType.Cash) it.copy(type = PaymentMethodType.Electronic) else it } }
        assertEquals(emptyList<BackupIssue>(), validateBackup(file))
    }
}
