package it.pinnella.spicci.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface PaymentMethodDao {
    @Insert
    suspend fun insert(method: PaymentMethodEntity): Long

    @Query("SELECT * FROM payment_method ORDER BY position")
    suspend fun getAll(): List<PaymentMethodEntity>
}
