package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.ExpenseEntity
import it.pinnella.spicci.domain.calc.dayRange
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.validateExpenseDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExpenseRepository(db: AppDatabase) {
    private val dao = db.expenseDao()

    /** Expenses whose date falls in [month], newest day first. */
    fun observeMonth(month: YearMonth): Flow<List<Expense>> {
        val range = month.dayRange()
        return dao.observeBetween(range.start.toEpochDay(), range.endInclusive.toEpochDay())
            .map { list -> list.map { it.toDomain() } }
    }

    /**
     * Saves a new expense and returns its id. The draft must pass [validateExpenseDraft]
     * against [today]; [createdAtMillis] is the creation moment from the injected clock.
     */
    suspend fun add(draft: ExpenseDraft, today: LocalDate, createdAtMillis: Long): Long {
        val errors = validateExpenseDraft(draft, today)
        require(errors.isEmpty()) { "Invalid expense draft: $errors" }
        return dao.insert(
            ExpenseEntity(
                amountCents = checkNotNull(draft.amountCents),
                dateEpochDay = draft.date.toEpochDay(),
                categoryId = checkNotNull(draft.categoryId),
                createdAt = createdAtMillis,
            ),
        )
    }
}

private fun ExpenseEntity.toDomain() = Expense(
    id = id,
    amountCents = amountCents,
    date = LocalDate.ofEpochDay(dateEpochDay),
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    paymentMethodId = paymentMethodId,
    note = note,
    createdAt = createdAt,
)
