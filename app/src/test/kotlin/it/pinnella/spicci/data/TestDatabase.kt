package it.pinnella.spicci.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.backup.BackupDocuments
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.PaymentMethodNames
import it.pinnella.spicci.data.db.SeedCallback
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.Clock

val TestMethodNames = PaymentMethodNames(
    cash = "Contanti", electronic = "Pagamento elettronico", card = "Carta", transfer = "Bonifico", payPal = "PayPal",
)

val DefaultPaymentMethods = listOf("Contanti", "Pagamento elettronico", "Carta", "Bonifico", "PayPal")

/** Real Room on an in-memory SQLite, as the app builds it but without a file. */
fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder<AppDatabase>(ApplicationProvider.getApplicationContext<Context>())
        .setDriver(BundledSQLiteDriver())
        .addCallback(SeedCallback(TestMethodNames))
        .build()

/** Raw SQL for test set-ups the app has no screen for yet (archiving arrives in M5). */
suspend fun AppDatabase.sql(statement: String) {
    useWriterConnection { it.executeSQL(statement) }
}

/** A fresh DataStore on its own temporary file (one DataStore per file per process). */
fun testPreferences(): DataStore<Preferences> {
    val file = File.createTempFile("spicci-test-", ".preferences_pb").apply { delete() }
    file.deleteOnExit()
    return PreferenceDataStoreFactory.create(produceFile = { file })
}

/** file:// uris opened as plain files, in place of the system picker's content uris. */
val FileDocuments = BackupDocuments(
    // FileOutputStream truncates, as the "wt" mode of the app.
    openForWriting = { uri -> FileOutputStream(requireNotNull(uri.path)) },
    openForReading = { uri -> FileInputStream(requireNotNull(uri.path)) },
    delete = { uri -> File(requireNotNull(uri.path)).delete() },
)

/** The app's container on an in-memory database, a fresh DataStore and plain files. */
fun testContainer(clock: Clock, database: AppDatabase = inMemoryDatabase()): AppContainer =
    AppContainer(
        database = database,
        clock = clock,
        preferences = testPreferences(),
        documents = FileDocuments,
        appVersion = "0.5.0-test",
        methodNames = TestMethodNames,
    )
