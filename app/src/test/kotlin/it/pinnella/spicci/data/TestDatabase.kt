package it.pinnella.spicci.data

import android.content.Context
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.SeedCallback

val DefaultPaymentMethods = listOf("Contanti", "Carta", "Bonifico")

/** Real Room on an in-memory SQLite, as the app builds it but without a file. */
fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder<AppDatabase>(ApplicationProvider.getApplicationContext<Context>())
        .setDriver(BundledSQLiteDriver())
        .addCallback(SeedCallback(DefaultPaymentMethods))
        .build()

/** Raw SQL for test set-ups the app has no screen for yet (archiving arrives in M5). */
suspend fun AppDatabase.sql(statement: String) {
    useWriterConnection { it.executeSQL(statement) }
}
