package it.pinnella.spicci.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert
    suspend fun insert(category: CategoryEntity): Long

    /** All categories, archived included: old expenses still need name, colour and icon. */
    @Query("SELECT * FROM category ORDER BY position, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE archived = 0 ORDER BY position, id")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun get(id: Long): CategoryEntity?

    /** The active categories in their order: the list the user reorders. */
    @Query("SELECT * FROM category WHERE archived = 0 ORDER BY position, id")
    suspend fun activeInOrder(): List<CategoryEntity>

    @Query("UPDATE category SET name = :name, colorIndex = :colorIndex, iconKey = :iconKey WHERE id = :id")
    suspend fun update(id: Long, name: String, colorIndex: Int, iconKey: String): Int

    @Query("UPDATE category SET archived = :archived, position = :position WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, position: Int): Int

    @Query("UPDATE category SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int): Int

    /** Its subcategories go with it (ON DELETE CASCADE). An expense still using it makes this fail (RESTRICT). */
    @Query("DELETE FROM category WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Insert
    suspend fun insertSubcategory(subcategory: SubcategoryEntity): Long

    /** All subcategories, archived included, grouped by category and ordered by position. */
    @Query("SELECT * FROM subcategory ORDER BY categoryId, position, id")
    fun observeAllSubcategories(): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategory WHERE id = :id")
    suspend fun subcategory(id: Long): SubcategoryEntity?

    /** The active subcategories of [categoryId] in their order: the list the user reorders. */
    @Query("SELECT * FROM subcategory WHERE categoryId = :categoryId AND archived = 0 ORDER BY position, id")
    suspend fun activeSubcategoriesInOrder(categoryId: Long): List<SubcategoryEntity>

    @Query("UPDATE subcategory SET name = :name WHERE id = :id")
    suspend fun setSubcategoryName(id: Long, name: String): Int

    @Query("UPDATE subcategory SET archived = :archived, position = :position WHERE id = :id")
    suspend fun setSubcategoryArchived(id: Long, archived: Boolean, position: Int): Int

    @Query("UPDATE subcategory SET position = :position WHERE id = :id")
    suspend fun setSubcategoryPosition(id: Long, position: Int): Int

    @Query("DELETE FROM subcategory WHERE id = :id")
    suspend fun deleteSubcategory(id: Long): Int
}

/** Sum of the expenses of one day in one category. */
data class DayCategoryTotalRow(val dateEpochDay: Long, val categoryId: Long, val totalCents: Long)

/** Number of expenses of one day (F21: the months and years with expenses are built from these). */
data class DayCountRow(val dateEpochDay: Long, val expenseCount: Int)

/** Use of one category or subcategory, see domain/calc/MostUsed.kt. */
data class UsageRow(val id: Long, val recentCount: Int, val lastCreatedAt: Long?)

@Dao
interface ExpenseDao {
    /** Also used to put back a deleted expense with its own id and createdAt. */
    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity): Int

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("SELECT * FROM expense WHERE id = :id")
    suspend fun get(id: Long): ExpenseEntity?

    // F8, F18: "without expenses" is a count; the rule itself is domain/validation/Deletion.kt.
    @Query("SELECT COUNT(*) FROM expense WHERE categoryId = :categoryId")
    suspend fun countForCategory(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM expense WHERE subcategoryId = :subcategoryId")
    suspend fun countForSubcategory(subcategoryId: Long): Int

    @Query("SELECT COUNT(*) FROM expense WHERE paymentMethodId = :paymentMethodId")
    suspend fun countForPaymentMethod(paymentMethodId: Long): Int

    /** F17: creation moment of the first expense ever entered; null without expenses. */
    @Query("SELECT MIN(createdAt) FROM expense")
    fun observeFirstCreatedAt(): Flow<Long?>

    /** F22: date of the oldest expense, as epoch day; null without expenses. */
    @Query("SELECT MIN(dateEpochDay) FROM expense")
    fun observeFirstDay(): Flow<Long?>

    /** F21: expenses per day, to list the months and years that have any. */
    @Query("SELECT dateEpochDay, COUNT(*) AS expenseCount FROM expense GROUP BY dateEpochDay")
    fun observeDayCounts(): Flow<List<DayCountRow>>

    /** F21: deletes the expenses of a day range, both ends included, in one statement; returns how many. */
    @Query("DELETE FROM expense WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay")
    suspend fun deleteBetween(fromEpochDay: Long, toEpochDay: Long): Int

    /** Expenses dated after [epochDay]: the ones the Home mentions when they lie beyond the current month. */
    @Query("SELECT COUNT(*) FROM expense WHERE dateEpochDay > :epochDay")
    fun observeCountAfter(epochDay: Long): Flow<Int>

    /** Expenses of a day range, both ends included. The range comes from YearMonth.dayRange(). */
    @Query(
        """
        SELECT * FROM expense
        WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
        """,
    )
    fun observeBetween(fromEpochDay: Long, toEpochDay: Long): Flow<List<ExpenseEntity>>

    /**
     * Totals per (day, category) of a day range, both ends included: the only sums of Home and reports
     * (docs/PIANO-TECNICO.md, section 4). No filter on archived: their expenses count everywhere (rule 9).
     */
    @Query(
        """
        SELECT dateEpochDay, categoryId, SUM(amountCents) AS totalCents
        FROM expense
        WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        GROUP BY dateEpochDay, categoryId
        """,
    )
    fun observeDayCategoryTotals(fromEpochDay: Long, toEpochDay: Long): Flow<List<DayCategoryTotalRow>>

    /** Same as [observeDayCategoryTotals], only the expenses paid with one of [methodIds] (F26). */
    @Query(
        """
        SELECT dateEpochDay, categoryId, SUM(amountCents) AS totalCents
        FROM expense
        WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay AND paymentMethodId IN (:methodIds)
        GROUP BY dateEpochDay, categoryId
        """,
    )
    fun observeDayCategoryTotalsPaidWith(
        fromEpochDay: Long,
        toEpochDay: Long,
        methodIds: List<Long>,
    ): Flow<List<DayCategoryTotalRow>>

    /** Expenses of one category in a day range (Spese di categoria), newest day first, archived subcategories included. */
    @Query(
        """
        SELECT * FROM expense
        WHERE categoryId = :categoryId AND dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
        """,
    )
    fun observeCategoryBetween(categoryId: Long, fromEpochDay: Long, toEpochDay: Long): Flow<List<ExpenseEntity>>

    /** Same as [observeCategoryBetween], only the expenses paid with one of [methodIds] (F26). */
    @Query(
        """
        SELECT * FROM expense
        WHERE categoryId = :categoryId AND dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
            AND paymentMethodId IN (:methodIds)
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
        """,
    )
    fun observeCategoryBetweenPaidWith(
        categoryId: Long,
        fromEpochDay: Long,
        toEpochDay: Long,
        methodIds: List<Long>,
    ): Flow<List<ExpenseEntity>>

    /** Per category: expenses dated from [fromEpochDay] on, and the latest creation moment. */
    @Query(
        """
        SELECT categoryId AS id,
               SUM(CASE WHEN dateEpochDay >= :fromEpochDay THEN 1 ELSE 0 END) AS recentCount,
               MAX(createdAt) AS lastCreatedAt
        FROM expense
        GROUP BY categoryId
        """,
    )
    fun observeCategoryUsage(fromEpochDay: Long): Flow<List<UsageRow>>

    /** Same as [observeCategoryUsage], per subcategory. */
    @Query(
        """
        SELECT subcategoryId AS id,
               SUM(CASE WHEN dateEpochDay >= :fromEpochDay THEN 1 ELSE 0 END) AS recentCount,
               MAX(createdAt) AS lastCreatedAt
        FROM expense
        WHERE subcategoryId IS NOT NULL
        GROUP BY subcategoryId
        """,
    )
    fun observeSubcategoryUsage(fromEpochDay: Long): Flow<List<UsageRow>>
}

@Dao
interface PaymentMethodDao {
    @Insert
    suspend fun insert(method: PaymentMethodEntity): Long

    @Query("SELECT * FROM payment_method ORDER BY position, id")
    suspend fun getAll(): List<PaymentMethodEntity>

    /** All methods, archived included: old expenses still show their method. */
    @Query("SELECT * FROM payment_method ORDER BY position, id")
    fun observeAll(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_method WHERE id = :id")
    suspend fun get(id: Long): PaymentMethodEntity?

    /** The active methods in their order: the list the user reorders. */
    @Query("SELECT * FROM payment_method WHERE archived = 0 ORDER BY position, id")
    suspend fun activeInOrder(): List<PaymentMethodEntity>

    @Query("UPDATE payment_method SET name = :name WHERE id = :id")
    suspend fun setName(id: Long, name: String): Int

    @Query("UPDATE payment_method SET type = :type, position = :position WHERE id = :id")
    suspend fun setType(id: Long, type: String, position: Int): Int

    @Query("UPDATE payment_method SET archived = :archived, position = :position WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, position: Int): Int

    @Query("UPDATE payment_method SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int): Int

    @Query("DELETE FROM payment_method WHERE id = :id")
    suspend fun delete(id: Long): Int
}

@Dao
interface BudgetDao {
    /** Every budget value, oldest first. Few rows: one per month the user changed it. */
    @Query("SELECT * FROM budget ORDER BY validFromMonth")
    fun observeAll(): Flow<List<BudgetEntity>>

    /** Writes the value of one month, replacing the one already there. */
    @Upsert
    suspend fun upsert(budget: BudgetEntity)

    /** Removes the values that start after [monthKey] (yyyymm): a moved clock or an import can leave them. */
    @Query("DELETE FROM budget WHERE validFromMonth > :monthKey")
    suspend fun deleteAfter(monthKey: Int): Int
}

/**
 * Whole tables, for the backup (docs/PIANO-TECNICO.md, section 5). Call these only inside one
 * transaction: a read transaction for the export, a write transaction for the import.
 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM category ORDER BY id")
    suspend fun categories(): List<CategoryEntity>

    @Query("SELECT * FROM subcategory ORDER BY id")
    suspend fun subcategories(): List<SubcategoryEntity>

    @Query("SELECT * FROM payment_method ORDER BY id")
    suspend fun paymentMethods(): List<PaymentMethodEntity>

    @Query("SELECT * FROM budget ORDER BY validFromMonth")
    suspend fun budgets(): List<BudgetEntity>

    @Query("SELECT * FROM expense ORDER BY id")
    suspend fun expenses(): List<ExpenseEntity>

    // Deletes, children before parents.
    @Query("DELETE FROM expense")
    suspend fun deleteExpenses()

    @Query("DELETE FROM subcategory")
    suspend fun deleteSubcategories()

    @Query("DELETE FROM category")
    suspend fun deleteCategories()

    @Query("DELETE FROM payment_method")
    suspend fun deletePaymentMethods()

    @Query("DELETE FROM budget")
    suspend fun deleteBudgets()

    // Inserts with the ids of the file, parents before children.
    @Insert
    suspend fun insertCategories(rows: List<CategoryEntity>)

    @Insert
    suspend fun insertSubcategories(rows: List<SubcategoryEntity>)

    @Insert
    suspend fun insertPaymentMethods(rows: List<PaymentMethodEntity>)

    @Insert
    suspend fun insertBudgets(rows: List<BudgetEntity>)

    @Insert
    suspend fun insertExpenses(rows: List<ExpenseEntity>)
}
