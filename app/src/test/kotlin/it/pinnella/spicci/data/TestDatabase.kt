package it.pinnella.spicci.data

import android.content.Context
import androidx.room3.Room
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
