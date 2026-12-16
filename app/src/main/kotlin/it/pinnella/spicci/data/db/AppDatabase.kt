package it.pinnella.spicci.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import it.pinnella.spicci.domain.model.PaymentMethodType

@Database(
    entities = [
        CategoryEntity::class,
        SubcategoryEntity::class,
        PaymentMethodEntity::class,
        BudgetEntity::class,
        ExpenseEntity::class,
    ],
    version = 2,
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

/** The names the app itself gives to payment methods, from strings.xml through the caller. */
data class PaymentMethodNames(
    val cash: String,
    /** "Pagamento elettronico": the generic method (F25). */
    val electronic: String,
    val card: String,
    val transfer: String,
    val payPal: String,
)

/** Inserts the default payment methods only when the database file is created, never on later openings. */
class SeedCallback(private val names: PaymentMethodNames) : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        seedPaymentMethods(connection, names)
    }
}

internal fun seedPaymentMethods(connection: SQLiteConnection, names: PaymentMethodNames) {
    val methods = listOf(
        names.cash to PaymentMethodType.Cash,
        names.electronic to PaymentMethodType.ElectronicGeneric,
        names.card to PaymentMethodType.Electronic,
        names.transfer to PaymentMethodType.Electronic,
        names.payPal to PaymentMethodType.Electronic,
    )
    connection.prepare("INSERT INTO payment_method (name, type, position, archived) VALUES (?, ?, ?, 0)").use { statement ->
        methods.forEachIndexed { position, (name, type) ->
            statement.bindText(1, name)
            statement.bindText(2, type.key)
            statement.bindLong(3, position.toLong())
            statement.step()
            statement.reset()
        }
    }
}
