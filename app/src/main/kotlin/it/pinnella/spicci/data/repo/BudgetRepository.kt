package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.BudgetEntity
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.validation.isValidBudgetAmount
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * F10: one value per month of validity. Saving always writes the row of the CURRENT month
 * (inserting or replacing it), so the budget of every past month never changes (criterion 6).
 * It also removes the values of later months, so "the change applies from the current month"
 * stays true after a moved clock or an import (docs/SPEC.md, "Budget e mesi successivi").
 */
class BudgetRepository(private val db: AppDatabase) {
    private val dao = db.budgetDao()

    /** Every value, oldest first. Pass them to [it.pinnella.spicci.domain.calc.budgetFor]. */
    fun observeAll(): Flow<List<Budget>> = dao.observeAll().map { rows ->
        rows.map { Budget(validFrom = monthFromKey(it.validFromMonth), amountCents = it.amountCents) }
    }

    /**
     * Sets the budget from the month of [today] on. [amountCents] must pass [isValidBudgetAmount]
     * (greater than zero, at most the keypad limit).
     */
    suspend fun setFromCurrentMonth(amountCents: Long, today: LocalDate) {
        require(isValidBudgetAmount(amountCents)) { "Invalid budget amount: $amountCents" }
        val month = monthKey(YearMonth.from(today))
        db.withWriteTransaction {
            dao.upsert(BudgetEntity(validFromMonth = month, amountCents = amountCents))
            dao.deleteAfter(month)
        }
    }
}

/** The month as stored in the budget table: yyyymm, for example 202611. */
internal fun monthKey(month: YearMonth): Int = month.year * 100 + month.monthValue

internal fun monthFromKey(key: Int): YearMonth = YearMonth.of(key / 100, key % 100)
