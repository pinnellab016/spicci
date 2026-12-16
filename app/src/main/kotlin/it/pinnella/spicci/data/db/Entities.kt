package it.pinnella.spicci.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

// Schema version 2 (docs/PIANO-TECNICO.md, section 3): version 1 plus payment_method.type (M9). Any change needs a new version, a migration, a migration test and the exported schema.

@Entity(
    tableName = "category",
    indices = [Index("position")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** 0..9, see SpicciColors.categories. */
    val colorIndex: Int,
    /** Stable key such as "cart"; an unknown key falls back to a generic icon. */
    val iconKey: String,
    val position: Int,
    val archived: Boolean = false,
)

@Entity(
    tableName = "subcategory",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        // Target of the composite foreign key from expense: it guarantees that the
        // subcategory of an expense belongs to the expense's category.
        Index(value = ["id", "categoryId"], unique = true),
        Index(value = ["categoryId", "position"]),
    ],
)
data class SubcategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val position: Int,
    val archived: Boolean = false,
)

@Entity(tableName = "payment_method")
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** F25: PaymentMethodType.key. The default is only for the column added by the migration 1 -> 2. */
    @ColumnInfo(defaultValue = "electronic") val type: String,
    val position: Int,
    val archived: Boolean = false,
)

@Entity(tableName = "budget")
data class BudgetEntity(
    /** First month of validity as yyyymm, for example 202611. */
    @PrimaryKey val validFromMonth: Int,
    val amountCents: Long,
)

@Entity(
    tableName = "expense",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SubcategoryEntity::class,
            parentColumns = ["id", "categoryId"],
            childColumns = ["subcategoryId", "categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["dateEpochDay", "createdAt"]),
        Index(value = ["categoryId", "dateEpochDay"]),
        // Covers the composite foreign key; still serves lookups by subcategory alone.
        Index(value = ["subcategoryId", "categoryId"]),
        Index(value = ["paymentMethodId"]),
    ],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Always > 0, checked in domain/validation before every insert. */
    val amountCents: Long,
    /** Calendar day without time or zone: LocalDate.toEpochDay(). */
    val dateEpochDay: Long,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val paymentMethodId: Long? = null,
    val note: String? = null,
    /** Creation moment, milliseconds UTC. Orders expenses within a day. */
    val createdAt: Long,
)
