package it.pinnella.spicci.domain.model

import java.time.LocalDate
import java.time.YearMonth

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

data class Subcategory(
    val id: Long,
    /** The only category it belongs to. */
    val categoryId: Long,
    val name: String,
    val position: Int,
    val archived: Boolean,
)

data class PaymentMethod(
    val id: Long,
    val name: String,
    val position: Int,
    val archived: Boolean,
)

/** F10: the monthly budget, valid from [validFrom] until the next value (docs/SPEC.md, rule 4). */
data class Budget(
    val validFrom: YearMonth,
    /** Euro cents, always > 0. */
    val amountCents: Long,
)

/**
 * What was spent on one day in one category (docs/PIANO-TECNICO.md, section 4). The Home and the three
 * reports take every sum from this one shape, so their totals agree by construction (criterion 8).
 */
data class DayCategoryTotal(
    val date: LocalDate,
    val categoryId: Long,
    /** Euro cents, > 0: only days and categories with expenses exist. */
    val amountCents: Long,
)
