package it.pinnella.spicci.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

/**
 * M0 technical proof: one table only. The full schema arrives in M1, still as version 1,
 * because no M0 build ever opens the database on a phone.
 */
@Database(entities = [PaymentMethodEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun paymentMethodDao(): PaymentMethodDao
}
