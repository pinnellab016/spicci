package it.pinnella.spicci

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.SeedCallback
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers

/**
 * Manual dependency injection: one instance per process, created by [SpicciApp].
 * Tests build their own with an in-memory database and a fixed clock.
 */
class AppContainer(
    val database: AppDatabase,
    /** The only source of "today" and "now" in the app. */
    val clock: Clock,
) {
    val categoryRepository = CategoryRepository(database)
    val expenseRepository = ExpenseRepository(database)
    val paymentMethodRepository = PaymentMethodRepository(database)
    val budgetRepository = BudgetRepository(database)

    /** The last deleted expense, for the "Annulla" of the snackbar. Lives as long as the process. */
    val recentlyDeleted = RecentlyDeleted()

    companion object {
        fun create(context: Context): AppContainer {
            val appContext = context.applicationContext
            val defaultPaymentMethods = listOf(
                appContext.getString(R.string.payment_method_cash),
                appContext.getString(R.string.payment_method_card),
                appContext.getString(R.string.payment_method_transfer),
            )
            val database = Room.databaseBuilder<AppDatabase>(appContext, AppDatabase.FILE_NAME)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(SeedCallback(defaultPaymentMethods))
                .build()
            return AppContainer(database, DeviceZoneClock)
        }
    }
}

/**
 * System clock that reads the phone's time zone on every call, so "today" follows a zone change
 * without restarting the app. Stored dates never depend on it: they are calendar days.
 */
private object DeviceZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}
