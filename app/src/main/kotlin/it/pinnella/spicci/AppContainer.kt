package it.pinnella.spicci

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import it.pinnella.spicci.data.backup.BackupDocuments
import it.pinnella.spicci.data.backup.BackupService
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.Migration1To2
import it.pinnella.spicci.data.db.PaymentMethodNames
import it.pinnella.spicci.data.db.SeedCallback
import it.pinnella.spicci.data.prefs.LastExportStore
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
 * Tests build their own with an in-memory database, a fixed clock and plain files.
 */
class AppContainer(
    val database: AppDatabase,
    /** The only source of "today" and "now" in the app. */
    val clock: Clock,
    preferences: DataStore<Preferences>,
    /** Opens the files picked for export and import. */
    val documents: BackupDocuments,
    /** versionName: written into backup files (informative only) and shown in Settings, "Informazioni". */
    val appVersion: String,
    /** The names of the payment methods the app creates by itself. */
    methodNames: PaymentMethodNames,
) {
    val categoryRepository = CategoryRepository(database)
    val expenseRepository = ExpenseRepository(database)
    val paymentMethodRepository = PaymentMethodRepository(database)
    val budgetRepository = BudgetRepository(database)
    val lastExportStore = LastExportStore(preferences)
    val backupService = BackupService(database, lastExportStore, clock, appVersion, methodNames)

    /** The last deleted expense, for the "Annulla" of the snackbar. Lives as long as the process. */
    val recentlyDeleted = RecentlyDeleted()

    companion object {
        fun create(context: Context): AppContainer {
            val appContext = context.applicationContext
            val methodNames = PaymentMethodNames(
                cash = appContext.getString(R.string.payment_method_cash),
                electronic = appContext.getString(R.string.payment_method_electronic),
                card = appContext.getString(R.string.payment_method_card),
                transfer = appContext.getString(R.string.payment_method_transfer),
                payPal = appContext.getString(R.string.payment_method_paypal),
            )
            val database = Room.databaseBuilder<AppDatabase>(appContext, AppDatabase.FILE_NAME)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(SeedCallback(methodNames))
                .addMigrations(Migration1To2(methodNames))
                .build()
            val preferences = PreferenceDataStoreFactory.create {
                appContext.preferencesDataStoreFile(PREFERENCES_NAME)
            }
            val appVersion = appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()
            return AppContainer(
                database = database,
                clock = DeviceZoneClock,
                preferences = preferences,
                documents = BackupDocuments.of(appContext.contentResolver),
                appVersion = appVersion,
                methodNames = methodNames,
            )
        }

        private const val PREFERENCES_NAME = "spicci"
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
