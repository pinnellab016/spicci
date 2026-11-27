package it.pinnella.spicci.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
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

    @Query("SELECT name FROM category WHERE archived = 0")
    suspend fun activeNames(): List<String>

    @Query("SELECT MAX(position) FROM category")
    suspend fun maxPosition(): Int?

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int
}

@Dao
interface ExpenseDao {
    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    /** Expenses of a day range, both ends included. The range comes from YearMonth.dayRange(). */
    @Query(
        """
        SELECT * FROM expense
        WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
        """,
    )
    fun observeBetween(fromEpochDay: Long, toEpochDay: Long): Flow<List<ExpenseEntity>>
}

@Dao
interface PaymentMethodDao {
    @Insert
    suspend fun insert(method: PaymentMethodEntity): Long

    @Query("SELECT * FROM payment_method ORDER BY position, id")
    suspend fun getAll(): List<PaymentMethodEntity>
}
