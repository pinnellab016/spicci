package it.pinnella.spicci.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "payment_method")
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int,
    val archived: Boolean = false,
)
