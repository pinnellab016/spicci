package it.pinnella.spicci.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection

@Database(
    entities = [
        CategoryEntity::class,
        SubcategoryEntity::class,
        PaymentMethodEntity::class,
        BudgetEntity::class,
        ExpenseEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun budgetDao(): BudgetDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val FILE_NAME = "spicci.db"
    }
}

/**
 * Inserts the default payment methods (Contanti, Carta, Bonifico) only when the database file
 * is created, never on later openings. Names come from strings.xml through the caller.
 */
class SeedCallback(private val paymentMethodNames: List<String>) : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        seedPaymentMethods(connection, paymentMethodNames)
    }
}

internal fun seedPaymentMethods(connection: SQLiteConnection, names: List<String>) {
    connection.prepare("INSERT INTO payment_method (name, position, archived) VALUES (?, ?, 0)").use { statement ->
        names.forEachIndexed { position, name ->
            statement.bindText(1, name)
            statement.bindLong(2, position.toLong())
            statement.step()
            statement.reset()
        }
    }
}
