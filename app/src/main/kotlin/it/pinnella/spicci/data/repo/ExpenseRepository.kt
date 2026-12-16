package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.ExpenseEntity
import it.pinnella.spicci.data.db.UsageRow
import it.pinnella.spicci.domain.calc.DayCount
import it.pinnella.spicci.domain.calc.DeletionPeriod
import it.pinnella.spicci.domain.calc.ExpensePeriods
import it.pinnella.spicci.domain.calc.Usage
import it.pinnella.spicci.domain.calc.dayRange
import it.pinnella.spicci.domain.calc.epochDayRange
import it.pinnella.spicci.domain.calc.expensePeriods
import it.pinnella.spicci.domain.calc.mostUsedWindowStart
import it.pinnella.spicci.domain.model.DayCategoryTotal
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.domain.validation.normalizeNote
import it.pinnella.spicci.domain.validation.validateExpenseDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExpenseRepository(private val db: AppDatabase) {
    private val dao = db.expenseDao()
    private val categoryDao = db.categoryDao()

    /** Expenses whose date falls in [month], newest day first. */
    fun observeMonth(month: YearMonth): Flow<List<Expense>> {
        val range = month.dayRange()
        return dao.observeBetween(range.start.toEpochDay(), range.endInclusive.toEpochDay())
            .map { list -> list.map { it.toDomain() } }
    }

    /** F22: the date of the oldest expense (the month picker goes back to its year); null without expenses. */
    fun observeFirstDate(): Flow<LocalDate?> = dao.observeFirstDay().map { it?.let(LocalDate::ofEpochDay) }

    /** F21: the months and years that have expenses, with their counts. */
    fun observePeriods(): Flow<ExpensePeriods> = dao.observeDayCounts().map { rows ->
        expensePeriods(rows.map { DayCount(LocalDate.ofEpochDay(it.dateEpochDay), it.expenseCount) })
    }

    /** F21: deletes every expense of [period] for good, in one statement (all or nothing). Returns how many went. */
    suspend fun deletePeriod(period: DeletionPeriod): Int {
        val range = period.epochDayRange()
        return dao.deleteBetween(range.first, range.last)
    }

    /** How many expenses are dated after the last day of [month] (they appear in no screen until that month arrives). */
    fun observeCountAfter(month: YearMonth): Flow<Int> = dao.observeCountAfter(month.atEndOfMonth().toEpochDay())

    /**
     * Totals per (day, category) from the first day of [from] to the last day of [to]: the source of
     * every sum of Home and reports (criterion 8). Archived categories included (rule 9).
     * [methodIds] (F26, from methodIdsFor) counts only the expenses paid with those methods; null counts them all.
     */
    fun observeDayCategoryTotals(
        from: YearMonth,
        to: YearMonth,
        methodIds: Set<Long>? = null,
    ): Flow<List<DayCategoryTotal>> {
        require(from <= to) { "Empty month range: $from..$to" }
        val first = from.atDay(1).toEpochDay()
        val last = to.atEndOfMonth().toEpochDay()
        val rows = if (methodIds == null) {
            dao.observeDayCategoryTotals(first, last)
        } else {
            dao.observeDayCategoryTotalsPaidWith(first, last, methodIds.toList())
        }
        return rows.map { list -> list.map { DayCategoryTotal(LocalDate.ofEpochDay(it.dateEpochDay), it.categoryId, it.totalCents) } }
    }

    /** Spese di categoria (F12): the expenses of [categoryId] dated in [month], newest day first; [methodIds] as above. */
    fun observeCategoryMonth(categoryId: Long, month: YearMonth, methodIds: Set<Long>? = null): Flow<List<Expense>> {
        val range = month.dayRange()
        val first = range.start.toEpochDay()
        val last = range.endInclusive.toEpochDay()
        val rows = if (methodIds == null) {
            dao.observeCategoryBetween(categoryId, first, last)
        } else {
            dao.observeCategoryBetweenPaidWith(categoryId, first, last, methodIds.toList())
        }
        return rows.map { list -> list.map { it.toDomain() } }
    }

    suspend fun get(id: Long): Expense? = dao.get(id)?.toDomain()

    /** F8, F18: how many stored expenses use [item]. Zero (and no undo waiting) means it can be deleted. */
    suspend fun countUsing(item: ListItem): Int = when (item) {
        is ListItem.Category -> dao.countForCategory(item.id)
        is ListItem.Subcategory -> dao.countForSubcategory(item.id)
        is ListItem.PaymentMethod -> dao.countForPaymentMethod(item.id)
    }

    /**
     * Saves a new expense and returns its id. The draft must pass [validateExpenseDraft]
     * against [today], subcategory owner included; [createdAtMillis] comes from the injected clock.
     */
    suspend fun add(draft: ExpenseDraft, today: LocalDate, createdAtMillis: Long): Long =
        db.withWriteTransaction {
            checkDraft(draft, today)
            dao.insert(draft.toEntity(id = 0, createdAt = createdAtMillis))
        }

    /**
     * Replaces the fields of expense [id] with [draft], keeping its id and creation moment.
     * Returns false if the expense no longer exists.
     */
    suspend fun update(id: Long, draft: ExpenseDraft, today: LocalDate): Boolean =
        db.withWriteTransaction {
            val current = dao.get(id)
            if (current == null) {
                false
            } else {
                checkDraft(draft, today)
                dao.update(draft.toEntity(id = id, createdAt = current.createdAt)) == 1
            }
        }

    /** Deletes expense [id] at once and returns it, so it can be put back; null if already gone. */
    suspend fun delete(id: Long): Expense? =
        db.withWriteTransaction {
            val current = dao.get(id)
            if (current != null) dao.delete(id)
            current?.toDomain()
        }

    /**
     * Puts back an expense removed by [delete], identical: same id and same creation moment
     * (docs/SPEC.md, "Annullamento dell'eliminazione"). Ids are never reused (AUTOINCREMENT),
     * so the id is still free even if other expenses were added in the meantime.
     */
    suspend fun restore(expense: Expense) {
        require(expense.amountCents > 0) { "Amount not positive: ${expense.amountCents}" }
        dao.insert(expense.toEntity())
    }

    /** F9 data for categories, with the 90-day window ending [today]. */
    fun observeCategoryUsage(today: LocalDate): Flow<Map<Long, Usage>> =
        dao.observeCategoryUsage(mostUsedWindowStart(today).toEpochDay()).map(::toUsageMap)

    /** F9 data for subcategories, with the 90-day window ending [today]. */
    fun observeSubcategoryUsage(today: LocalDate): Flow<Map<Long, Usage>> =
        dao.observeSubcategoryUsage(mostUsedWindowStart(today).toEpochDay()).map(::toUsageMap)

    /** F17: creation moment (milliseconds UTC) of the first expense entered; null without expenses. */
    fun observeFirstCreatedAt(): Flow<Long?> = dao.observeFirstCreatedAt()

    private suspend fun checkDraft(draft: ExpenseDraft, today: LocalDate) {
        val owner = draft.subcategoryId?.let { categoryDao.subcategory(it)?.categoryId }
        val errors = validateExpenseDraft(draft, today, subcategoryOwnerId = owner)
        require(errors.isEmpty()) { "Invalid expense draft: $errors" }
    }
}

private fun toUsageMap(rows: List<UsageRow>): Map<Long, Usage> =
    rows.associate { it.id to Usage(recentCount = it.recentCount, lastCreatedAt = it.lastCreatedAt) }

private fun ExpenseDraft.toEntity(id: Long, createdAt: Long) = ExpenseEntity(
    id = id,
    amountCents = checkNotNull(amountCents),
    dateEpochDay = date.toEpochDay(),
    categoryId = checkNotNull(categoryId),
    subcategoryId = subcategoryId,
    paymentMethodId = paymentMethodId,
    note = normalizeNote(note),
    createdAt = createdAt,
)

private fun Expense.toEntity() = ExpenseEntity(
    id = id,
    amountCents = amountCents,
    dateEpochDay = date.toEpochDay(),
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    paymentMethodId = paymentMethodId,
    note = note,
    createdAt = createdAt,
)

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
