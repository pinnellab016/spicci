package it.pinnella.spicci.domain.model

import java.time.LocalDate

data class Category(
    val id: Long,
    val name: String,
    /** 0..9: one of the ten category colours. */
    val colorIndex: Int,
    val iconKey: String,
    val position: Int,
    val archived: Boolean,
)

data class Expense(
    val id: Long,
    /** Euro cents, always > 0. */
    val amountCents: Long,
    /** Calendar day, no time and no zone. */
    val date: LocalDate,
    val categoryId: Long,
    val subcategoryId: Long?,
    val paymentMethodId: Long?,
    val note: String?,
    /** Creation moment in milliseconds UTC; only orders expenses within the same day. */
    val createdAt: Long,
)
